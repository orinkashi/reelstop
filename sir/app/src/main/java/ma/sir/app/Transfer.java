package ma.sir.app;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Watch side of the transfer. The exchange is described in sir-phone/.../Transfer.java. */
final class Transfer {
    interface Progress { void on(int done, int total); }

    /** Sends the GPX files the phone does not have yet; returns how many. */
    static int send(InputStream in, OutputStream out, File dir, Progress p) throws IOException {
        DataInputStream i = new DataInputStream(new BufferedInputStream(in));
        DataOutputStream o = new DataOutputStream(new BufferedOutputStream(out));
        if (!"SIR1".equals(i.readUTF())) throw new IOException("not Sir");
        Map<String, Integer> have = new HashMap<>();
        for (int n = i.readInt(); n > 0; n--) { String name = i.readUTF(); have.put(name, i.readInt()); }

        List<File> todo = new ArrayList<>();
        File[] all = dir == null ? null : dir.listFiles((d, n) -> n.matches("Sir_[0-9_-]+\\.gpx"));
        if (all != null) for (File f : all) {
            Integer size = have.get(f.getName());
            if (size == null || size != f.length()) todo.add(f);
        }
        o.writeInt(todo.size());
        int done = 0;
        byte[] buf = new byte[8192];
        for (File f : todo) {
            o.writeUTF(f.getName()); o.writeInt((int) f.length());
            try (FileInputStream fi = new FileInputStream(f)) {
                for (int r; (r = fi.read(buf)) > 0; ) o.write(buf, 0, r);
            }
            p.on(++done, todo.size());
        }
        o.flush();
        if (i.readInt() != todo.size()) throw new IOException("not all saved");
        return todo.size();
    }

    private Transfer() { }
}
