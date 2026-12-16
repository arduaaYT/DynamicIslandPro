package com.dynamicisland.samsung;

import android.app.Notification;
import android.content.Intent;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class IslandNotificationService extends NotificationListenerService {

    public static final String ACTION_NEW_NOTIFICATION = "com.dynamicisland.samsung.NEW_NOTIFICATION";
    public static final String EXTRA_APP_PKG = "app_pkg";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_IS_SYSTEM = "is_system";

    private static final Set<String> IGNORED_SYSTEM_PKGS = new HashSet<String>(Arrays.asList(
            "android",
            "com.android.systemui",
            "com.android.providers.downloads",
            "com.android.providers.downloads.ui",
            "com.android.vending",
            "com.google.android.gms",
            "com.samsung.android.lool",
            "com.sec.android.daemonapp",
            "com.samsung.android.app.smartcapture",
            "com.samsung.android.mdx",
            "com.samsung.android.game.gametools"
    ));

    private String lastSignature = "";
    private long lastPostTimeMs = 0L;

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || getPackageName().equals(pkg)) return;

        Notification notif = sbn.getNotification();
        if (notif == null || notif.extras == null) return;

        // Süreğen, temizlenemeyen, grup özeti veya ön plan servisi bildirimlerini yoksay
        int flags = notif.flags;
        if ((flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
        if ((flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) return;
        if ((flags & Notification.FLAG_NO_CLEAR) != 0) return;
        if ((flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

        // İlerleme çubuğu, servis, sistem veya medya oynatıcı bildirimlerini yoksay
        String cat = notif.category;
        if (Notification.CATEGORY_PROGRESS.equals(cat)
                || Notification.CATEGORY_SERVICE.equals(cat)
                || Notification.CATEGORY_SYSTEM.equals(cat)
                || Notification.CATEGORY_TRANSPORT.equals(cat)) {
            return;
        }

        // Sessiz / çok düşük öncelikli bildirimleri yoksay
        if (notif.priority <= Notification.PRIORITY_MIN) return;

        Bundle extras = notif.extras;
        CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textCs = extras.getCharSequence(Notification.EXTRA_TEXT);

        String title = titleCs != null ? titleCs.toString().trim() : "";
        String text = textCs != null ? textCs.toString().trim() : "";
        if (title.isEmpty() && text.isEmpty()) return;

        // Aynı bildirimin arka arkaya tekrarlanmasını engelle (10 saniye koruma)
        String sig = pkg + "|" + title + "|" + text;
        long now = System.currentTimeMillis();
        if (sig.equals(lastSignature) && (now - lastPostTimeMs) < 10000L) {
            return;
        }
        lastSignature = sig;
        lastPostTimeMs = now;

        boolean isSystem = IGNORED_SYSTEM_PKGS.contains(pkg)
                || pkg.startsWith("com.android.")
                || pkg.startsWith("com.sec.android.");

        Intent intent = new Intent(ACTION_NEW_NOTIFICATION);
        intent.setPackage(getPackageName());
        intent.putExtra(EXTRA_APP_PKG, pkg);
        intent.putExtra(EXTRA_TITLE, title);
        intent.putExtra(EXTRA_TEXT, text);
        intent.putExtra(EXTRA_IS_SYSTEM, isSystem);
        sendBroadcast(intent);
    }
}
