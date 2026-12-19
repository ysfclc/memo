package app.memo.fixture;

import android.app.Activity;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class FixtureActivity extends Activity {
    private RecordDb db;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        db = new RecordDb(this);
    }
    @Override public void onResume() {
        super.onResume();
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(24, 24, 24, 24);
        scroll.addView(list);
        TextView heading = new TextView(this);
        heading.setText("Memo fixture records");
        heading.setTextSize(22);
        list.addView(heading);
        try (Cursor c = db.getReadableDatabase().query("records", new String[]{"id","value","source","invocation"}, null, null, null, null, "id DESC")) {
            while (c.moveToNext()) {
                TextView item = new TextView(this);
                item.setText("Record " + c.getLong(0) + "\n" + c.getString(1) + "\n" + c.getString(2) + "\n" + c.getString(3));
                item.setPadding(0, 20, 0, 20);
                list.addView(item);
            }
        }
        setContentView(scroll);
    }
    @Override public void onDestroy() { db.close(); super.onDestroy(); }
}
