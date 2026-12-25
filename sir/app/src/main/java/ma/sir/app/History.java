package ma.sir.app;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Saved runs: one small text file each, named by start time (yyyy-MM-dd_HH-mm-ss.txt).
 * Line 1 = type, line 2 = "5.20 km · 28:10 · 5:25 min/km", then one "lat,lon" per line ("-" where a pause split the route).
 */
final class History {
    private static final String NAME = "yyyy-MM-dd_HH-mm-ss";

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "history");
        d.mkdirs();
        return d;
    }

    static File fileFor(Context c, Date start) {
        return new File(dir(c), new SimpleDateFormat(NAME, Locale.US).format(start) + ".txt");
    }

    /** Newest first. */
    static List<File> list(Context c) {
        File[] a = dir(c).listFiles((d, n) -> n.endsWith(".txt"));
        List<File> l = new ArrayList<>(a == null ? Collections.<File>emptyList() : Arrays.asList(a));
        Collections.sort(l, (x, y) -> y.getName().compareTo(x.getName()));
        return l;
    }

    /** {type, summary} */
    static String[] header(File f) {
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            String t = r.readLine(), s = r.readLine();
            return new String[]{t == null ? "running" : t, s == null ? "" : clean(s)};
        } catch (Exception e) { return new String[]{"running", ""}; }
    }

    static String clean(String summary) { return summary.replace("Akhir kherja: ", ""); }

    /** " · 5:25 min/km" for a run, " · 18.4 km/h" for a ride, "" if the distance is too short to mean anything. */
    static String pace(String type, double km, long ms) {
        if (km <= 0.05 || ms <= 0) return "";
        if ("cycling".equals(type)) return String.format(Locale.US, " · %.1f km/h", km / (ms / 3600000.0));
        long s = (long) (ms / 1000 / km);
        return String.format(Locale.US, " · %d:%02d min/km", s / 60, s % 60);
    }

    /** Splits the summary for the small screen: {"5.20 km · 28:10", "5:25 min/km" or ""}. */
    static String[] split(String summary) {
        String[] a = summary.split(" · ");
        return a.length < 3 ? new String[]{summary, ""} : new String[]{a[0] + " · " + a[1], a[2]};
    }

    static double km(String summary) {
        try { return Double.parseDouble(summary.split(" ")[0]); } catch (Exception e) { return 0; }
    }

    static String date(File f) {
        try {
            Date d = new SimpleDateFormat(NAME, Locale.US).parse(f.getName().replace(".txt", ""));
            return new SimpleDateFormat("dd/MM · HH:mm", Locale.US).format(d);
        } catch (Exception e) { return f.getName(); }
    }

    /** Version 1.1 kept only the last run in one file: move it into the history. */
    static void importOldRoute(Context c) {
        File old = new File(c.getFilesDir(), "last_route.txt");
        if (old.exists()) old.renameTo(fileFor(c, new Date(old.lastModified())));
    }

    private History() { }
}
