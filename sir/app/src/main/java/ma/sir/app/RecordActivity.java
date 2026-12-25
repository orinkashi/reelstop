package ma.sir.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.widget.TextView;

/** "Congratulations" after a run that beat an old time. Tap to go on to the circuit. */
public class RecordActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String head = "🏆\nCongratulations!\nRecord jdid\n";
        SpannableString s = new SpannableString(head + getIntent().getStringExtra("record"));
        s.setSpan(new RelativeSizeSpan(2f), 0, 2, 0);
        s.setSpan(new RelativeSizeSpan(1.15f), head.length(), s.length(), 0);
        TextView t = new TextView(this);
        t.setText(s);
        t.setGravity(Gravity.CENTER); t.setTextSize(17);
        t.setTextColor(0xFFFFFFFF); t.setBackgroundColor(0xFFC43E00);
        t.setOnClickListener(v -> {
            startActivity(new Intent(this, RouteActivity.class).putExtra("file", getIntent().getStringExtra("file")));
            finish();
        });
        setContentView(t);
    }
}
