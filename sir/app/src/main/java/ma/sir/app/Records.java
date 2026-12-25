package ma.sir.app;

import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Best time from the start to each whole kilometre, kept apart for running and cycling. */
final class Records {
    private static final Pattern PT =
        Pattern.compile("<trkpt lat=\"([-0-9.]+)\" lon=\"([-0-9.]+)\">.*<time>([^<]+)</time>");

    /**
     * Compares a finished run with the best times and saves the better ones.
     * @param kmTimes active ms at 1 km, 2 km, 3 km…
     * @return the message for the longest distance beaten, or null. A distance done for the first time is not a record.
     */
    static synchronized String offer(SharedPreferences prefs, String type, List<Long> kmTimes) {
        String msg = null;
        SharedPreferences.Editor e = prefs.edit();
        for (int km = kmTimes.size(); km >= 1; km--) {
            String key = "best_" + type + "_" + km;
            long t = kmTimes.get(km - 1), old = prefs.getLong(key, 0);
            if (old != 0 && t >= old) continue;
            e.putLong(key, t);
            // A second of difference at least, so the two times shown are never the same.
            if (old != 0 && msg == null && old / 1000 > t / 1000)
                msg = km + " km f " + MainActivity.fmt(t) + "\n(9bel: " + MainActivity.fmt(old) + ")";
        }
        e.apply();
        return msg;
    }

    /** Once: learn the best times from the runs recorded before records existed. */
    static void learnOldRuns(SharedPreferences prefs, File dir) {
        if (prefs.getBoolean("records_learned", false)) return;
        File[] all = dir == null ? null : dir.listFiles((d, n) -> n.endsWith(".gpx"));
        if (all != null) for (File f : all) {
            String[] type = {"running"};
            List<Long> t = fromGpx(f, type);
            offer(prefs, type[0], t);
        }
        prefs.edit().putBoolean("records_learned", true).apply();
    }

    static List<Long> fromGpx(File f, String[] type) {
        List<Long> out = new ArrayList<>();
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            double m = 0, la = 0, lo = 0;
            long active = 0, last = 0;
            boolean pen = false;
            for (String s; (s = r.readLine()) != null; ) {
                if (s.contains("<type>cycling")) type[0] = "cycling";
                if (s.contains("</trkseg>")) pen = false;   // pause
                Matcher k = PT.matcher(s);
                if (!k.find()) continue;
                double a = Double.parseDouble(k.group(1)), o = Double.parseDouble(k.group(2));
                long t = iso.parse(k.group(3)).getTime();
                if (pen) {
                    m += metres(la, lo, a, o);
                    active += t - last;
                    while (m >= (out.size() + 1) * 1000) out.add(active);
                }
                la = a; lo = o; last = t; pen = true;
            }
        } catch (Exception ignored) { }
        return out;
    }

    private static double metres(double a1, double o1, double a2, double o2) {
        double p1 = Math.toRadians(a1), p2 = Math.toRadians(a2);
        double x = Math.sin((p2 - p1) / 2), y = Math.sin(Math.toRadians(o2 - o1) / 2);
        return 2 * 6371000 * Math.asin(Math.sqrt(x * x + Math.cos(p1) * Math.cos(p2) * y * y));
    }

    private Records() { }
}
