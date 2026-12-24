package com.omar.dftar;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Updates the app's page from the site without a new APK.
 * The page is always opened from file://, so the data saved on the phone stays the same.
 * A downloaded page that fails to start twice is dropped and the page inside the APK is used.
 */
final class Updater {
    private static final String SITE = "https://orinkashi.github.io/reelstop/index.html";
    private static final String ASSET = "file:///android_asset/index.html";
    private static final Pattern VERSION = Pattern.compile("<meta name=\"dftar-version\" content=\"(\\d{1,9})\">");
    private static final long EVERY_MS = 60_000;

    private final Context ctx;
    private final SharedPreferences prefs;
    private final File page;
    private final int bundled;
    private long lastCheck;
    private volatile boolean busy;

    Updater(Context c) {
        ctx = c.getApplicationContext();
        prefs = ctx.getSharedPreferences("dftar-update", Context.MODE_PRIVATE);
        page = new File(ctx.getFilesDir(), "web/index.html");
        int v = 0;
        try {
            v = version(read(ctx.getAssets().open("index.html")));
        } catch (Exception ignored) {
        }
        bundled = v;
    }

    /** The address to open now. Counts one start; ready() clears the count. */
    String url() {
        int v = downloaded();
        if (v <= bundled) {
            page.delete();
            return ASSET;
        }
        int fails = prefs.getInt("starts", 0);
        if (fails >= 2) {
            prefs.edit().putInt("bad", v).putInt("starts", 0).commit();
            page.delete();
            return ASSET;
        }
        prefs.edit().putInt("starts", fails + 1).commit();
        return "file://" + page.getAbsolutePath();
    }

    void ready() {
        prefs.edit().putInt("starts", 0).apply();
    }

    /** Looks for a newer page in the background; runs onNew once it is saved. */
    void check(final Runnable onNew) {
        long now = System.currentTimeMillis();
        if (busy || Math.abs(now - lastCheck) < EVERY_MS) {
            return;
        }
        lastCheck = now;
        busy = true;
        new Thread(new Runnable() {
            public void run() {
                try {
                    if (download()) {
                        onNew.run();
                    }
                } catch (Exception ignored) {
                    // No network: try again at the next opening.
                } finally {
                    busy = false;
                }
            }
        }).start();
    }

    private boolean download() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(SITE).openConnection();
        try {
            c.setConnectTimeout(10_000);
            c.setReadTimeout(20_000);
            c.setUseCaches(false);
            String tag = prefs.getString("etag", null);
            if (tag != null) {
                c.setRequestProperty("If-None-Match", tag);
            }
            if (c.getResponseCode() != 200 || !"https".equals(c.getURL().getProtocol())) {
                return false;
            }
            byte[] b = read(c.getInputStream());
            String s = new String(b, "UTF-8");
            int v = version(b);
            boolean whole = b.length > 20_000 && s.contains("<title>Dftar</title>") && s.trim().endsWith("</html>");
            if (!whole) {
                return false;
            }
            boolean fresh = v > Math.max(bundled, downloaded()) && v != prefs.getInt("bad", 0);
            if (fresh) {
                File tmp = new File(page.getParentFile(), "index.tmp");
                page.getParentFile().mkdirs();
                FileOutputStream out = new FileOutputStream(tmp);
                try {
                    out.write(b);
                    out.getFD().sync();
                } finally {
                    out.close();
                }
                if (!tmp.renameTo(page)) {
                    return false;
                }
                prefs.edit().putInt("starts", 0).commit();
            }
            prefs.edit().putString("etag", c.getHeaderField("ETag")).apply();
            return fresh;
        } finally {
            c.disconnect();
        }
    }

    private int downloaded() {
        try {
            return page.exists() ? version(read(new FileInputStream(page))) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private static int version(byte[] b) throws Exception {
        Matcher m = VERSION.matcher(new String(b, 0, Math.min(b.length, 4000), "UTF-8"));
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private static byte[] read(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 8_000_000) {
                    throw new Exception("too big");
                }
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }
}
