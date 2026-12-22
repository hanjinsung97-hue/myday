package io.github.hanjinsung97hue.mydaywidget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

/** 위젯을 누르면 잠깐 거쳐서 "나의 일상"을 열어요 */
public final class OpenActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        open(this, new Store(this).url());
        finish();
    }

    static void open(Activity a, String url) {
        try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException e) { Toast.makeText(a, "브라우저를 찾지 못했어요", Toast.LENGTH_LONG).show(); }
    }
}
