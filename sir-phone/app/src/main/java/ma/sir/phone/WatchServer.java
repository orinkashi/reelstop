package ma.sir.phone;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

/** Waits for the watch over Bluetooth (no pairing needed) and saves the runs it sends. */
class WatchServer extends Thread {
    static final UUID SERVICE = UUID.fromString("5a1d3c52-7b0e-4c1c-9a55-51e000000001");   // same in the watch app
    static final String NAME = Transfer.NAME;

    interface Listener { void on(String state, String text, int n); }

    private final BluetoothAdapter bt;
    private final File dir;
    private final int timeoutMs;
    private final Listener listener;
    private volatile boolean closed;
    private volatile BluetoothServerSocket server;
    private volatile BluetoothSocket socket;

    WatchServer(BluetoothAdapter bt, File dir, int timeoutMs, Listener l) {
        this.bt = bt; this.dir = dir; this.timeoutMs = timeoutMs; this.listener = l;
    }

    private void tell(String state, String text, int n) { if (!closed) listener.on(state, text, n); }

    @Override public void run() {
        try {
            server = bt.listenUsingInsecureRfcommWithServiceRecord("Sir", SERVICE);
            tell("wait", "", 0);
            socket = server.accept(timeoutMs);
        } catch (IOException | SecurityException e) {
            tell("error", "L montre ma bantch. 3awd jerreb w 9erreb l montre l tilifoun.", 0);
            shut();
            return;
        }
        try {
            tell("receive", "", 0);
            int n = Transfer.receive(socket.getInputStream(), socket.getOutputStream(), dir,
                i -> tell("receive", "", i));
            tell("done", "", n);
        } catch (IOException e) {
            tell("error", "T9et3at l connexion. 3awd jerreb.", 0);
        }
        shut();
    }

    void close() { closed = true; shut(); }

    private void shut() {
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
    }
}
