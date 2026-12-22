package io.github.hanjinsung97hue.mydaywidget;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import java.util.ArrayList;
import java.util.List;

/** 본앱을 열어 줄 브라우저 고르기 */
final class Browser {
    static final String SERVICE = "android.support.customtabs.action.CustomTabsService";
    private static final String CHROME = "com.android.chrome";

    private static List<String> all(Context c) {
        List<String> out = new ArrayList<>();
        for (ResolveInfo r : c.getPackageManager().queryIntentServices(new Intent(SERVICE), 0)) out.add(r.serviceInfo.packageName);
        return out;
    }

    /** 연결할 때 쓰던 브라우저 → 크롬 → 그 밖의 브라우저. 없으면 null */
    static String pick(Context c) {
        List<String> all = all(c);
        String linked = new Store(c).browser();
        if (linked != null && all.contains(linked)) return linked;
        if (all.contains(CHROME)) return CHROME;
        return all.isEmpty() ? null : all.get(0);
    }

    static String fromReferrer(Context c, Uri r) {
        String p = r != null && "android-app".equals(r.getScheme()) ? r.getHost() : null;
        return p != null && all(c).contains(p) ? p : null;
    }

    private Browser() {}
}
