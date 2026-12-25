package ma.sir.phone;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Shows the runs received from the watch. The screens are in assets/index.html; this class gives them files and Bluetooth. */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final int ASK_PERMISSION = 1, ASK_DISCOVERABLE = 2, VISIBLE_S = 120;
    private WebView web;
    private WatchServer server;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(0xFF101214);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        // OpenStreetMap asks every app to say who it is.
        web.getSettings().setUserAgentString(web.getSettings().getUserAgentString() + " SirPhone/1.0 (github.com/orinkashi/reelstop)");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (!HOST.equals(r.getUrl().getHost())) return null;
                String p = r.getUrl().getPath().substring(1);
                String mime = p.endsWith(".js") ? "text/javascript" : p.endsWith(".css") ? "text/css" : "text/html";
                try { return new WebResourceResponse(mime, "utf-8", getAssets().open(p)); }
                catch (IOException e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null, null); }
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (HOST.equals(r.getUrl().getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception ignored) { }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "Native");
        setContentView(web);
        web.loadUrl("https://" + HOST + "/index.html");
    }

    private File runsDir() {
        File d = new File(getFilesDir(), "runs");
        d.mkdirs();
        return d;
    }

    private class Bridge {
        /** [{name, size}] */
        @JavascriptInterface public String list() {
            JSONArray a = new JSONArray();
            File[] fs = runsDir().listFiles((d, n) -> n.matches(WatchServer.NAME));
            if (fs != null) for (File f : fs) try {
                a.put(new JSONObject().put("name", f.getName()).put("size", f.length()));
            } catch (Exception ignored) { }
            return a.toString();
        }
        @JavascriptInterface public String read(String name) {
            if (!name.matches(WatchServer.NAME)) return "";
            try { return new String(Files.readAllBytes(new File(runsDir(), name).toPath()), StandardCharsets.UTF_8); }
            catch (IOException e) { return ""; }
        }
        @JavascriptInterface public void sync() { runOnUiThread(MainActivity.this::askPermission); }
        @JavascriptInterface public void cancel() { runOnUiThread(MainActivity.this::stopServer); }
    }

    // ---- Receiving from the watch: permission -> make the phone visible -> wait for the watch ----

    private void askPermission() {
        BluetoothAdapter bt = getSystemService(BluetoothManager.class).getAdapter();
        if (bt == null) { tell("error", "Had tilifoun ma fihch Bluetooth", 0); return; }
        String[] need = {Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE};
        if (Build.VERSION.SDK_INT >= 31 && (checkSelfPermission(need[0]) != PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(need[1]) != PackageManager.PERMISSION_GRANTED)) requestPermissions(need, ASK_PERMISSION);
        else askDiscoverable();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code != ASK_PERMISSION) return;
        boolean ok = r.length > 0;
        for (int x : r) ok &= x == PackageManager.PERMISSION_GRANTED;
        if (ok) askDiscoverable();
        else tell("error", "Khassni l permission dyal Bluetooth. Che3elha f Settings → Apps → Sir.", 0);
    }

    /** The system dialog also turns Bluetooth on if it is off. */
    private void askDiscoverable() {
        try {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, VISIBLE_S), ASK_DISCOVERABLE);
        } catch (Exception e) { tell("error", "Bluetooth ma bghach yt7ell", 0); }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != ASK_DISCOVERABLE) return;
        if (result == RESULT_CANCELED) { tell("error", "Khassek t9bel bach l montre tl9a tilifoun", 0); return; }
        stopServer();
        server = new WatchServer(getSystemService(BluetoothManager.class).getAdapter(), runsDir(), VISIBLE_S * 1000, this::tell);
        server.start();
    }

    private void stopServer() {
        if (server != null) server.close();
        server = null;
    }

    private void tell(String state, String text, int n) {
        runOnUiThread(() -> web.evaluateJavascript(
            "onSync(" + JSONObject.quote(state) + "," + JSONObject.quote(text) + "," + n + ")", null));
    }

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        stopServer();
        web.destroy();
        super.onDestroy();
    }
}
