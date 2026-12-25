package ma.sir.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** All saved runs, newest first. Tap one to see its circuit. */
public class HistoryActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        List<File> files = History.list(this);
        List<String> rows = new ArrayList<>();
        double total = 0;
        for (File f : files) {
            String[] head = History.header(f);
            total += History.km(head[1]);
            String[] s = History.split(head[1]);
            rows.add(("cycling".equals(head[0]) ? "🚲 " : "🏃 ") + History.date(f) + "\n" + s[0] + (s[1].isEmpty() ? "" : "\n" + s[1]));
        }

        ListView list = new ListView(this);
        list.setBackgroundColor(Color.BLACK);
        TextView title = row(files.isEmpty() ? "Mazal ma kayna ta kherja"
            : String.format(Locale.US, "📋 %d kherjat · %.1f km", files.size(), total));
        title.setTextColor(0xFFFC5200);
        list.addHeaderView(title, null, false);
        TextView send = row("📲 Sifet l tilifoun");
        send.setBackgroundColor(0xFF262626);
        send.setOnClickListener(v -> startActivity(new Intent(this, SyncActivity.class)));
        list.addHeaderView(send, null, false);
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }
            @Override public Object getItem(int i) { return files.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup p) {
                TextView t = old instanceof TextView ? (TextView) old : row("");
                t.setText(rows.get(i));
                return t;
            }
        });
        list.setOnItemClickListener((p, v, pos, id) -> {
            int i = pos - list.getHeaderViewsCount();
            if (i >= 0 && i < files.size())
                startActivity(new Intent(this, RouteActivity.class).putExtra("file", files.get(i).getPath()));
        });
        setContentView(list);
    }

    private TextView row(String s) {
        float d = getResources().getDisplayMetrics().density;
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(14); t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight((int) (48 * d));
        t.setPadding((int) (8 * d), (int) (6 * d), (int) (8 * d), (int) (6 * d));
        return t;
    }
}
