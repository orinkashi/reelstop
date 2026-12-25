package ma.sir.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity implements LocationListener {
    private TextView gps, time, dist, pace, paceUnit, typeBtn, last;
    private Button main, stop;
    private String type = "running";
    private LocationManager lm;
    private boolean listening;
    private final Handler h = new Handler();
    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 500); }
    };

    static String fmt(long ms) {
        long s = ms / 1000, hh = s / 3600, mm = (s % 3600) / 60, ss = s % 60;
        return hh > 0 ? String.format(Locale.US, "%d:%02d:%02d", hh, mm, ss)
                      : String.format(Locale.US, "%02d:%02d", mm, ss);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.main);
        gps = findViewById(R.id.gps); time = findViewById(R.id.time); dist = findViewById(R.id.dist);
        pace = findViewById(R.id.pace); paceUnit = findViewById(R.id.paceUnit); typeBtn = findViewById(R.id.type);
        last = findViewById(R.id.last); main = findViewById(R.id.main); stop = findViewById(R.id.stop);
        History.importOldRoute(this);
        if (!RecService.running) new Thread(() ->
            Records.learnOldRuns(getSharedPreferences("sir", MODE_PRIVATE), getExternalFilesDir(null))).start();
        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        type = getSharedPreferences("sir", MODE_PRIVATE).getString("type", "running");

        typeBtn.setOnClickListener(v -> {
            if (RecService.running) return;
            type = "running".equals(type) ? "cycling" : "running";
            getSharedPreferences("sir", MODE_PRIVATE).edit().putString("type", type).apply();
            refresh();
        });
        main.setOnClickListener(v -> {
            if (!RecService.running) {
                if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    Toast.makeText(this, "Che3el Location f Settings dyal l montre", Toast.LENGTH_LONG).show();
                    return;
                }
                send(RecService.START);
            } else send(RecService.paused ? RecService.RESUME : RecService.PAUSE);
            h.postDelayed(this::refresh, 150);
        });
        stop.setOnClickListener(v ->
            Toast.makeText(this, "Ghbes 3lih chwiya bach tsali", Toast.LENGTH_SHORT).show());
        stop.setOnLongClickListener(v -> {
            send(RecService.STOP);
            // When the run is saved, show the circuit right away.
            h.postDelayed(() -> {
                refresh();
                java.io.File f = RecService.lastSaved;
                if (!RecService.running && f != null)
                    startActivity(new Intent(this, RecService.record == null ? RouteActivity.class : RecordActivity.class)
                        .putExtra("file", f.getPath()).putExtra("record", RecService.record));
            }, 600);
            return true;
        });
        last.setOnClickListener(v -> {
            if (!RecService.running) startActivity(new Intent(this, HistoryActivity.class));
        });
    }

    private void send(String action) {
        startService(new Intent(this, RecService.class).setAction(action).putExtra("type", type));
    }

    @Override protected void onResume() {
        super.onResume();
        // While not recording, listen to GPS only to show if it is ready.
        if (!RecService.running) startListening();
        h.post(tick);
    }

    @Override protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
        stopListening();
    }

    private void startListening() {
        if (listening) return;
        try { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this); listening = true; }
        catch (Exception ignored) { }
    }

    private void stopListening() {
        if (!listening) return;
        try { lm.removeUpdates(this); } catch (Exception ignored) { }
        listening = false;
    }

    private void refresh() {
        boolean run = RecService.running;
        if (run) stopListening(); else startListening();
        boolean bike = "cycling".equals(run ? RecService.type : type);

        long fixAge = SystemClock.elapsedRealtime() - RecService.lastFixMs;
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            gps.setText("GPS mtfi – che3lo f Settings"); gps.setTextColor(0xFFEF5350);
        } else if (RecService.lastFixMs == 0 || fixAge > 5000) {
            gps.setText("GPS: kayqelleb… (khrej l berra)"); gps.setTextColor(0xFFFFB300);
        } else {
            int acc = Math.round(RecService.accuracy);
            gps.setText("GPS ✓ ±" + acc + " m"); gps.setTextColor(acc <= RecService.MAX_ACCURACY_M ? 0xFF66BB6A : 0xFFFFB300);
        }

        long ms = run ? RecService.elapsedMs() : 0;
        double km = run ? RecService.distM / 1000 : 0;
        time.setText(fmt(ms));
        dist.setText(String.format(Locale.US, "%.2f", km));
        if (bike) {
            paceUnit.setText("km/h");
            pace.setText(km > 0.05 && ms > 0 ? String.format(Locale.US, "%.1f", km / (ms / 3600000.0)) : "--");
        } else {
            paceUnit.setText("min/km");
            if (km > 0.05) { long secPerKm = (long) (ms / 1000 / km); pace.setText(String.format(Locale.US, "%d:%02d", secPerKm / 60, secPerKm % 60)); }
            else pace.setText("--:--");
        }

        typeBtn.setText(bike ? "🚲 Bicyclette" + (run ? "" : "  ⇄") : "🏃 Jri" + (run ? "" : "  ⇄"));
        typeBtn.setAlpha(run ? 0.6f : 1f);
        if (!run) { main.setText("BDA"); main.setBackgroundColor(0xFFFC5200); }
        else if (RecService.paused) { main.setText("KMMEL"); main.setBackgroundColor(0xFF2E7D32); }
        else { main.setText("PAUSE"); main.setBackgroundColor(0xFF424242); }
        stop.setVisibility(run ? View.VISIBLE : View.GONE);
        time.setTextColor(run && RecService.paused ? 0xFFFFB300 : 0xFFFFFFFF);
        String l = getSharedPreferences("sir", MODE_PRIVATE).getString("last", "");
        last.setText(run ? "" : "📋 Historique" + (l.isEmpty() ? "" : "\n" + l));
    }

    @Override public void onLocationChanged(Location l) {
        RecService.accuracy = l.hasAccuracy() ? l.getAccuracy() : 99;
        RecService.lastFixMs = SystemClock.elapsedRealtime();
    }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
}
