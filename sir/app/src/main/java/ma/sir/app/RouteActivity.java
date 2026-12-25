package ma.sir.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.View;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;

/** Shows the shape of one saved run (extra "file") as a line on a black screen (no map: no internet on the watch). Tap to close. */
public class RouteActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        RouteView v = new RouteView(this, getIntent().getStringExtra("file"));
        v.setOnClickListener(x -> finish());
        setContentView(v);
    }

    static class RouteView extends View {
        private final ArrayList<double[]> pts = new ArrayList<>();   // null = break (pause)
        private String type = "running", summary = "", date = "";
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG),
            text = new Paint(Paint.ANTI_ALIAS_FLAG);

        RouteView(Context c, String file) {
            super(c);
            setBackgroundColor(0xFF000000);
            float d = getResources().getDisplayMetrics().density;
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(3.5f * d); line.setColor(0xFFFC5200);
            line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
            text.setColor(0xFFFFFFFF); text.setTextSize(12 * d); text.setTextAlign(Paint.Align.CENTER);
            if (file == null) return;
            date = History.date(new File(file));
            try (BufferedReader r = new BufferedReader(new FileReader(new File(file)))) {
                type = r.readLine(); summary = r.readLine();
                if (summary != null) summary = History.clean(summary);
                String s;
                while ((s = r.readLine()) != null) {
                    if (s.equals("-")) { pts.add(null); continue; }
                    String[] a = s.split(",");
                    if (a.length == 2) pts.add(new double[]{Double.parseDouble(a[0]), Double.parseDouble(a[1])});
                }
            } catch (Exception ignored) { }
        }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth(), h = getHeight();
            String[] s = History.split(summary == null ? "" : summary);
            c.drawText(("cycling".equals(type) ? "🚲 " : "🏃 ") + s[0], w / 2, 16 * d, text);
            c.drawText(date + (s[1].isEmpty() ? "" : " · " + s[1]), w / 2, 31 * d, text);

            double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
            int n = 0;
            for (double[] p : pts) if (p != null) {
                minLat = Math.min(minLat, p[0]); maxLat = Math.max(maxLat, p[0]);
                minLon = Math.min(minLon, p[1]); maxLon = Math.max(maxLon, p[1]); n++;
            }
            if (n < 2) { c.drawText("Ma kaynch circuit", w / 2, h / 2, text); return; }

            // Flat projection: 1 degree of longitude is shorter than 1 degree of latitude away from the equator.
            double k = Math.cos(Math.toRadians((minLat + maxLat) / 2));
            double spanX = Math.max((maxLon - minLon) * k, 1e-6), spanY = Math.max(maxLat - minLat, 1e-6);
            float pad = 14 * d, top = 40 * d, bottom = 22 * d;
            float boxW = w - 2 * pad, boxH = h - top - bottom;
            double scale = Math.min(boxW / spanX, boxH / spanY);
            float offX = pad + (float) (boxW - spanX * scale) / 2, offY = top + (float) (boxH - spanY * scale) / 2;

            Path path = new Path();
            boolean pen = false;
            float sx = 0, sy = 0, ex = 0, ey = 0; boolean first = true;
            for (double[] p : pts) {
                if (p == null) { pen = false; continue; }
                float x = offX + (float) ((p[1] - minLon) * k * scale);
                float y = offY + (float) ((maxLat - p[0]) * scale);
                if (!pen) { path.moveTo(x, y); pen = true; } else path.lineTo(x, y);
                if (first) { sx = x; sy = y; first = false; }
                ex = x; ey = y;
            }
            c.drawPath(path, line);
            dot.setColor(0xFF66BB6A); c.drawCircle(sx, sy, 5 * d, dot);   // start: green
            dot.setColor(0xFFFFFFFF); c.drawCircle(ex, ey, 5 * d, dot);   // end: white
            dot.setColor(0xFFEF5350); c.drawCircle(ex, ey, 3 * d, dot);

            Paint small = new Paint(text); small.setTextSize(10 * d); small.setColor(0xFF9E9E9E);
            c.drawText("khdar = bdya · byed = nihaya · kliki tsedd", w / 2, h - 7 * d, small);
        }
    }
}
