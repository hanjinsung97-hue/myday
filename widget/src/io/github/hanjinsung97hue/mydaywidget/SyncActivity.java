package io.github.hanjinsung97hue.mydaywidget;

import android.app.Activity;
import android.os.Bundle;

/** 본앱에서 숨기기를 바꾸면 불러요. 화면 없이 위젯만 새로 고치고, 넘겨받는 값은 없어요 */
public final class SyncActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SyncJob.now(getApplicationContext());
        finish();
    }
}
