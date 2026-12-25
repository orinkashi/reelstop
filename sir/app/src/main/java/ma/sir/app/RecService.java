package ma.sir.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.Vibrator;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Records the GPS track in the background (even when the watch screen turns off) and writes a GPX file. */
public class RecService extends Service implements LocationListener {
    static final String START = "start", PAUSE = "pause", RESUME = "resume", STOP = "stop";
    static final float MAX_ACCURACY_M = 30f;   // ignore points less precise than this
    static final float MIN_STEP_M = 3f;        // ignore GPS jitter when standing still

    // Shared state, read by the screen every half second.
    static volatile boolean running, paused;
    static volatile double distM;
    static volatile long activeMs, segStartMs;
    static volatile float accuracy = -1;
    static volatile long lastFixMs;
    static volatile String type = "running";
    static volatile int points;
    /** The route of the current run, for the circuit screen: {lat, lon}, or null where a pause split it. */
    static final java.util.ArrayList<double[]> track = new java.util.ArrayList<>();
    /** The run just saved in the history, or null if nothing was recorded. */
    static volatile File lastSaved;
    /** Text of the record beaten by that run, or null. */
    static volatile String record;

    private LocationManager lm;
    private PowerManager.WakeLock wake;
    private BufferedWriter gpx;
    private File file;
    private Date startDate;
    private Location prev;
    private boolean newSegment;
    private final java.util.ArrayList<Long> kmTimes = new java.util.ArrayList<>();   // active ms at each kilometre
    private long firstPointMs;
    private final SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);

    static long elapsedMs() {
        return activeMs + (running && !paused ? SystemClock.elapsedRealtime() - segStartMs : 0);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        String a = intent == null ? null : intent.getAction();
        if (START.equals(a) && !running) start(intent.getStringExtra("type"));
        else if (PAUSE.equals(a) && running && !paused) {
            activeMs += SystemClock.elapsedRealtime() - segStartMs;
            paused = true; prev = null; buzz(60);
        } else if (RESUME.equals(a) && running && paused) {
            segStartMs = SystemClock.elapsedRealtime();
            paused = false; newSegment = true; buzz(60);
        } else if (STOP.equals(a)) finish();
        return START_STICKY;
    }

    private void start(String t) {
        type = t == null ? "running" : t;
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        synchronized (track) { track.clear(); }
        lastSaved = null;   // never show an old circuit for a new run
        startDate = new Date();
        distM = 0; activeMs = 0; points = 0; prev = null; kmTimes.clear(); record = null; newSegment = false;
        segStartMs = SystemClock.elapsedRealtime();
        running = true; paused = false;
        try {
            String name = new SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(new Date());
            file = new File(getExternalFilesDir(null), "Sir_" + name + ".gpx");
            gpx = new BufferedWriter(new FileWriter(file));
            gpx.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<gpx version=\"1.1\" creator=\"Sir (Sony SmartWatch 3)\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
                + " <metadata><time>" + iso.format(new Date()) + "</time></metadata>\n"
                + " <trk><name>" + ("cycling".equals(type) ? "Bicyclette" : "Jri") + " b Sir</name><type>" + type + "</type>\n"
                + "  <trkseg>\n");
            gpx.flush();
        } catch (Exception e) { gpx = null; }

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sir:rec");
        wake.acquire();
        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        try { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this); } catch (SecurityException ignored) { }
        startForeground(1, notif());
        buzz(150);
    }

    private Notification notif() {
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("rec", "Tasjil", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "rec");
        } else b = new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_sir).setContentTitle("Sir kaysjjel…")
            .setContentText("Kliki bach trje3 l l'app").setContentIntent(pi).setOngoing(true).build();
    }

    @Override public void onLocationChanged(Location loc) {
        accuracy = loc.hasAccuracy() ? loc.getAccuracy() : 99;
        lastFixMs = SystemClock.elapsedRealtime();
        if (!running || paused || accuracy > MAX_ACCURACY_M) return;
        if (prev != null) {
            float d = prev.distanceTo(loc);
            if (d < MIN_STEP_M) return;          // jitter: wait for real movement
            distM += d;
            if (distM >= (kmTimes.size() + 1) * 1000) {
                while (distM >= (kmTimes.size() + 1) * 1000) kmTimes.add(elapsedMs() - firstPointMs);
                buzz(300);   // vibrate every kilometre
            }
        } else if (points == 0) firstPointMs = elapsedMs();
        prev = loc;
        writePoint(loc);
    }

    private void writePoint(Location l) {
        synchronized (track) {
            if (newSegment && !track.isEmpty()) track.add(null);   // break before the first point after a pause
            track.add(new double[]{l.getLatitude(), l.getLongitude()});
        }
        if (gpx == null) return;
        try {
            if (newSegment && points > 0) gpx.write("  </trkseg>\n  <trkseg>\n");
            newSegment = false;
            gpx.write(String.format(Locale.US, "   <trkpt lat=\"%.7f\" lon=\"%.7f\">%s<time>%s</time></trkpt>\n",
                l.getLatitude(), l.getLongitude(),
                l.hasAltitude() ? String.format(Locale.US, "<ele>%.1f</ele>", l.getAltitude()) : "",
                iso.format(new Date(l.getTime()))));
            gpx.flush();
            points++;
        } catch (Exception ignored) { }
    }

    private void finish() {
        if (!running) { stopSelf(); return; }
        if (!paused) activeMs += SystemClock.elapsedRealtime() - segStartMs;
        running = false; paused = false;
        try { lm.removeUpdates(this); } catch (Exception ignored) { }
        try {
            if (gpx != null) {
                // Exact totals for the phone app; other apps ignore this comment.
                gpx.write(String.format(Locale.US, "  </trkseg>\n </trk>\n <!-- sir m=%.1f ms=%d -->\n</gpx>\n", distM, activeMs));
                gpx.close();
            }
        } catch (Exception ignored) { }
        String summary;
        if (points < 2 && file != null) { file.delete(); summary = "Ma tsjjel walo (GPS ma l9ach)"; }
        else summary = String.format(Locale.US, "Akhir kherja: %.2f km · %s", distM / 1000, MainActivity.fmt(activeMs));
        if (points >= 2) {
            saveRoute(summary);
            record = Records.offer(getSharedPreferences("sir", MODE_PRIVATE), type, kmTimes);
        }
        getSharedPreferences("sir", MODE_PRIVATE).edit().putString("last", summary).apply();
        if (record == null) buzz(400);
        else {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(new long[]{0, 600, 200, 600, 200, 600, 200, 1500}, -1);
        }
        if (wake != null && wake.isHeld()) wake.release();
        stopForeground(true);
        stopSelf();
    }

    /** Adds the run to the history (see History for the file format). */
    private void saveRoute(String summary) {
        File f = History.fileFor(this, startDate);
        try (BufferedWriter w = new BufferedWriter(new FileWriter(f))) {
            w.write(type + "\n" + History.clean(summary) + History.pace(type, distM / 1000, activeMs) + "\n");
            synchronized (track) {
                for (double[] p : track) w.write(p == null ? "-\n" : String.format(Locale.US, "%.7f,%.7f\n", p[0], p[1]));
            }
            lastSaved = f;
        } catch (Exception ignored) { }
    }

    private void buzz(long ms) {
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null) v.vibrate(ms);
    }

    @Override public void onDestroy() {
        if (running) finish();
        super.onDestroy();
    }

    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
}
