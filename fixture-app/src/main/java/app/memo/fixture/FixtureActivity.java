package app.memo.fixture;

import android.app.Activity;
import android.database.Cursor;
import android.graphics.Color;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class FixtureActivity extends Activity {
    private RecordDb db;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        db = new RecordDb(this);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    @Override public void onResume() {
        super.onResume();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(246, 247, 251));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int horizontal = (int) (24 * getResources().getDisplayMetrics().density);
        int vertical = (int) (28 * getResources().getDisplayMetrics().density);
        list.setPadding(horizontal, vertical, horizontal, vertical);
        scroll.addView(list, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView eyebrow = text("MEMO · PHASE 1 TEST", 12, Color.rgb(76, 91, 135));
        list.addView(eyebrow);

        TextView heading = text("Memo Fixture", 28, Color.rgb(25, 30, 45));
        heading.setPadding(0, 10, 0, 12);
        list.addView(heading);

        TextView explanation = text(
            "This is the test companion, not the Memo app. Open the separate “Memo” app to use Talk, models, Live, Work and Browser. " +
            "This screen only displays records that Memo writes here after you approve the Phase 1 test action.",
            16, Color.rgb(70, 76, 92));
        explanation.setPadding(0, 0, 0, 24);
        list.addView(explanation);

        TextView section = text("Saved test records", 18, Color.rgb(25, 30, 45));
        list.addView(section);

        try (Cursor c = db.getReadableDatabase().query(
            "records",
            new String[]{"id", "value", "source", "invocation", "source_evidence_id", "source_digest"},
            null, null, null, null, "id DESC")) {
            if (!c.moveToFirst()) {
                TextView empty = text(
                    "No records yet. That is expected before the test runs. In the separate Memo app, open Talk and send the Phase 1 example.com task. Approve the exact “Example Domain” write when Memo asks. Return here to inspect the saved record.",
                    15, Color.rgb(70, 76, 92));
                empty.setPadding(0, 16, 0, 0);
                list.addView(empty);
            } else {
                do {
                    TextView item = text(
                        "Record " + c.getLong(0) + "\nValue: " + c.getString(1) +
                        "\nSource URL: " + c.getString(2) +
                        "\nInvocation: " + c.getString(3) +
                        "\nMemo evidence: " + c.getString(4) +
                        "\nSource SHA-256: " + c.getString(5),
                        14, Color.rgb(45, 50, 65));
                    item.setPadding(0, 20, 0, 20);
                    list.addView(item);
                } while (c.moveToNext());
            }
        }
        setContentView(scroll);
    }

    @Override public void onDestroy() {
        db.close();
        super.onDestroy();
    }
}
