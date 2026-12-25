package ma.sir.phone;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.function.IntConsumer;

/**
 * Phone side of the transfer (watch side: sir/.../Transfer.java).
 * Phone sends: "SIR1", count, then name + size of each run it has.
 * Watch sends: count, then name + size + bytes of each run the phone is missing.
 * Phone answers with the number of runs saved.
 */
final class Transfer {
    static final String MAGIC = "SIR1", NAME = "Sir_[0-9_-]+\\.gpx";
    private static final int MAX_FILES = 10000, MAX_SIZE = 30_000_000;

    static int receive(InputStream in, OutputStream out, File dir, IntConsumer progress) throws IOException {
        DataInputStream i = new DataInputStream(new BufferedInputStream(in));
        DataOutputStream o = new DataOutputStream(new BufferedOutputStream(out));
        File[] have = dir.listFiles((d, n) -> n.matches(NAME));
        if (have == null) have = new File[0];
        o.writeUTF(MAGIC); o.writeInt(have.length);
        for (File f : have) { o.writeUTF(f.getName()); o.writeInt((int) f.length()); }
        o.flush();

        int n = i.readInt();
        if (n < 0 || n > MAX_FILES) throw new IOException("bad count");
        for (int k = 0; k < n; k++) {
            String name = i.readUTF();
            int size = i.readInt();
            if (!name.matches(NAME) || size < 0 || size > MAX_SIZE) throw new IOException("bad file");
            byte[] data = new byte[size];
            i.readFully(data);
            // Write aside then rename, so a cut connection never leaves half a run.
            File tmp = new File(dir, "incoming.tmp");
            Files.write(tmp.toPath(), data);
            Files.move(tmp.toPath(), new File(dir, name).toPath(), StandardCopyOption.REPLACE_EXISTING);
            progress.accept(k + 1);
        }
        o.writeInt(n); o.flush();
        // Let the watch read the answer and hang up first.
        try { i.read(); } catch (IOException ignored) { }
        return n;
    }

    private Transfer() { }
}
