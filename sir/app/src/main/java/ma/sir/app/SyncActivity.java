package ma.sir.app;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Finds the phone running the Sir phone app over Bluetooth and sends it the runs it is missing. No pairing needed. */
public class SyncActivity extends Activity {
    private static final UUID SERVICE = UUID.fromString("5a1d3c52-7b0e-4c1c-9a55-51e000000001");   // same in the phone app
    private TextView text;
    private BluetoothAdapter bt;
    private volatile boolean gone, busy;
    private volatile BluetoothSocket socket;
    private final Map<BluetoothDevice, Short> phones = new LinkedHashMap<>();   // phone -> signal strength

    private final BroadcastReceiver found = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (BluetoothDevice.ACTION_FOUND.equals(i.getAction())) {
                BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                BluetoothClass k = d == null ? null : d.getBluetoothClass();
                if (k != null && k.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE)
                    phones.put(d, i.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE));
            } else if (searching) {
                searching = false;
                // Nearest phone first.
                List<BluetoothDevice> l = new ArrayList<>(phones.keySet());
                Collections.sort(l, (a, b) -> phones.get(b) - phones.get(a));
                new Thread(() -> { if (!tryAll(l)) fail(); }).start();
            }
        }
    };
    private boolean searching;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        text = new TextView(this);
        text.setGravity(Gravity.CENTER); text.setTextSize(15);
        text.setTextColor(0xFFFFFFFF); text.setBackgroundColor(0xFF000000);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        text.setPadding(pad, pad, pad, pad);
        text.setOnClickListener(v -> { if (!busy) begin(); });
        setContentView(text);
        IntentFilter f = new IntentFilter(BluetoothDevice.ACTION_FOUND);
        f.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        registerReceiver(found, f);
        bt = BluetoothAdapter.getDefaultAdapter();
        begin();
    }

    private void begin() {
        if (bt == null) { say("Ma kaynch Bluetooth"); return; }
        busy = true;
        say("📲 7ell Sir f tilifoun w kliki\n\"Jib mn l montre\"\n\nKanqelleb…");
        new Thread(() -> {
            if (!bt.isEnabled()) {
                bt.enable();
                for (int i = 0; i < 20 && !bt.isEnabled(); i++) nap(500);
            }
            // The phone used last time answers directly, without a search.
            String known = getSharedPreferences("sir", MODE_PRIVATE).getString("phone", null);
            if (known != null && tryAll(Collections.singletonList(bt.getRemoteDevice(known)))) return;
            runOnUiThread(() -> {
                if (gone) return;
                phones.clear();
                searching = true;
                if (!bt.startDiscovery()) { searching = false; fail(); }
            });
        }).start();
    }

    /** True if a phone answered (even if the transfer then failed). */
    private boolean tryAll(List<BluetoothDevice> list) {
        for (BluetoothDevice d : list) {
            if (gone) return true;
            BluetoothSocket s = null;
            try {
                bt.cancelDiscovery();
                s = d.createInsecureRfcommSocketToServiceRecord(SERVICE);
                socket = s;
                s.connect();
            } catch (IOException e) {
                close(s);
                continue;   // not our phone, or the phone app is not waiting
            }
            try {
                say("Kansifet…");
                int n = Transfer.send(s.getInputStream(), s.getOutputStream(), getExternalFilesDir(null),
                    (i, total) -> say("Kansifet… " + i + " / " + total));
                getSharedPreferences("sir", MODE_PRIVATE).edit().putString("phone", d.getAddress()).apply();
                busy = false;
                say(n == 0 ? "✓ Kolchi deja f tilifoun" : "✓ Tsiftat " + n + (n == 1 ? " kherja" : " kherjat"));
            } catch (IOException e) {
                busy = false;
                say("T9et3at l connexion.\nKliki bach t3awd");
            }
            close(s);
            return true;
        }
        return false;
    }

    private void fail() {
        busy = false;
        say("Ma l9itch tilifoun.\nKliki 3la \"Jib mn l montre\" f tilifoun, w mn ba3d kliki hna bach t3awd");
    }

    private void say(String s) { runOnUiThread(() -> { if (!gone) text.setText(s); }); }
    private static void nap(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) { } }
    private static void close(BluetoothSocket s) { try { if (s != null) s.close(); } catch (IOException ignored) { } }

    @Override protected void onDestroy() {
        gone = true;
        searching = false;
        unregisterReceiver(found);
        if (bt != null) bt.cancelDiscovery();
        close(socket);
        super.onDestroy();
    }
}
