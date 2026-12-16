package com.dynamicisland.samsung;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {

    private DeviceProfiler.DeviceProfile profile;
    private TextView deviceInfoText;
    private TextView sizingInfoText;
    private TextView permStatusText;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(IslandOverlayService.PREFS_NAME, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0A0C10"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Dynamic Island Pro");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(Lang.t(this,
                "Samsung Tablet/Telefon & Tüm Android Cihazlar İçin Uyarlanabilir Ada",
                "Adaptive Dynamic Island for Samsung Tablets/Phones & All Android"));
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        subtitle.setPadding(0, dp(4), 0, dp(18));
        root.addView(subtitle);

        // Dil Seçimi Kartı
        LinearLayout langCard = createCard();
        langCard.addView(createCardTitle(Lang.t(this, "🌐 Dil / Language", "🌐 Language / Dil")));
        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);

        boolean isEn = Lang.isEn(this);
        Button trBtn = createActionButton("🇹🇷 Türkçe", !isEn ? "#0284C7" : "#1E293B");
        trBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Lang.setLang(MainActivity.this, "tr");
                broadcastRefresh();
                recreate();
            }
        });
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        trLp.setMarginEnd(dp(8));
        langRow.addView(trBtn, trLp);

        Button enBtn = createActionButton("🇺🇸 English", isEn ? "#0284C7" : "#1E293B");
        enBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Lang.setLang(MainActivity.this, "en");
                broadcastRefresh();
                recreate();
            }
        });
        LinearLayout.LayoutParams enLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        langRow.addView(enBtn, enLp);

        langCard.addView(langRow);
        root.addView(langCard);

        LinearLayout deviceCard = createCard();
        deviceCard.addView(createCardTitle(Lang.t(this, "📱 Algılanan Cihaz Özellikleri", "📱 Detected Device Specs")));
        deviceInfoText = new TextView(this);
        deviceInfoText.setTextColor(Color.parseColor("#E2E8F0"));
        deviceInfoText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        deviceInfoText.setLineSpacing(dp(4), 1f);
        deviceCard.addView(deviceInfoText);
        root.addView(deviceCard);

        LinearLayout sizingCard = createCard();
        sizingCard.addView(createCardTitle(Lang.t(this, "📐 Otomatik Ada Boyutlandırma", "📐 Auto Island Sizing")));
        sizingInfoText = new TextView(this);
        sizingInfoText.setTextColor(Color.parseColor("#38BDF8"));
        sizingInfoText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sizingInfoText.setLineSpacing(dp(4), 1f);
        sizingCard.addView(sizingInfoText);
        root.addView(sizingCard);

        LinearLayout controlCard = createCard();
        controlCard.addView(createCardTitle(Lang.t(this, "⚙️ İzinler ve Kontrol", "⚙️ Permissions & Control")));

        permStatusText = new TextView(this);
        permStatusText.setTextColor(Color.parseColor("#FBBF24"));
        permStatusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        permStatusText.setPadding(0, 0, 0, dp(10));
        controlCard.addView(permStatusText);

        Button overlayBtn = createActionButton(
                Lang.t(this, "1. Üstte Gösterme İzni Ver", "1. Grant Overlay Permission"), "#1E293B");
        overlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        });
        controlCard.addView(overlayBtn);

        Button notifBtn = createActionButton(
                Lang.t(this, "2. Bildirim Erişimi (İsteğe Bağlı)", "2. Notification Access (Optional)"), "#1E293B");
        notifBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });
        controlCard.addView(notifBtn);

        LinearLayout startStopRow = new LinearLayout(this);
        startStopRow.setOrientation(LinearLayout.HORIZONTAL);
        startStopRow.setPadding(0, dp(6), 0, 0);

        Button startBtn = createActionButton(Lang.t(this, "Adayı Başlat", "Start Island"), "#0284C7");
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startIslandService();
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        sLp.setMarginEnd(dp(8));
        startStopRow.addView(startBtn, sLp);

        Button stopBtn = createActionButton(Lang.t(this, "Durdur", "Stop"), "#DC2626");
        stopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopService(new Intent(MainActivity.this, IslandOverlayService.class));
                Toast.makeText(MainActivity.this,
                        Lang.t(MainActivity.this, "Dynamic Island durduruldu", "Dynamic Island stopped"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        startStopRow.addView(stopBtn, stLp);

        controlCard.addView(startStopRow);
        root.addView(controlCard);

        LinearLayout notifCard = createCard();
        notifCard.addView(createCardTitle(Lang.t(this, "🔔 Bildirim Filtreleri ve Kontrolleri", "🔔 Notification Filters & Controls")));
        addSwitch(notifCard, Lang.t(this, "Adada Bildirimleri Göster", "Show Notifications in Island"), "notif_enabled", true);
        addSwitch(notifCard, Lang.t(this, "Gereksiz / Sistem Bildirimlerini Engelle", "Block System / Spam Notifications"), "notif_filter_system", true);
        addSwitch(notifCard, Lang.t(this, "Bildirim Gelince Adayı Otomatik Büyüt", "Auto-Expand on Notification"), "notif_auto_expand", true);
        addSwitch(notifCard, Lang.t(this, "Bildirim Kısmını Küçült (Kompakt Mod)", "Compact Notification Banner"), "notif_compact_mode", false);
        addSwitch(notifCard, Lang.t(this, "Rahatsız Etmeyin (DND) Modunda Gizle", "Hide in Do Not Disturb (DND)"), "notif_respect_dnd", true);
        root.addView(notifCard);

        LinearLayout visibilityCard = createCard();
        visibilityCard.addView(createCardTitle(Lang.t(this, "🎨 Görünüm ve Arayüz Yenilikleri", "🎨 Appearance & UI Enhancements")));
        addSwitch(visibilityCard, Lang.t(this, "Mavi Durum Noktasını Göster", "Show Blue Status Dot"), "show_dot", true);
        addSwitch(visibilityCard, Lang.t(this, "Cihaz Adını Göster", "Show Device Name"), "show_device_name", true);
        addSwitch(visibilityCard, Lang.t(this, "Şarj / Pil Yüzdesini Göster", "Show Battery Percentage"), "show_battery", true);
        addSwitch(visibilityCard, Lang.t(this, "Kapalı Adada Saati Göster", "Show Clock in Collapsed Pill"), "show_clock_collapsed", false);
        addSwitch(visibilityCard, Lang.t(this, "İnce Mavi Kenar Çizgisi", "Thin Blue Border"), "show_border", true);
        addSwitch(visibilityCard, Lang.t(this, "Modern Cam Parlama Efekti (Yeni)", "Modern Glass Glow Effect (New)"), "ui_glass_glow", false);
        addSwitch(visibilityCard, Lang.t(this, "Alt Pil İlerleme Çubuğu (Yeni)", "Bottom Battery Progress Bar (New)"), "ui_battery_bar", false);
        addSwitch(visibilityCard, Lang.t(this, "Hızlı Araçları Göster (Fener/Ses)", "Show Quick Tools (Torch/Sound)"), "ui_quick_actions", true);
        addSwitch(visibilityCard, Lang.t(this, "Medya Kontrolünü Göster", "Show Media Controls"), "ui_media_controls", true);
        addSwitch(visibilityCard, Lang.t(this, "Dokunma Titreşimi (Haptic)", "Haptic Feedback"), "haptic_feedback", true);
        root.addView(visibilityCard);

        LinearLayout tuneCard = createCard();
        tuneCard.addView(createCardTitle(Lang.t(this, "🎛️ İnce Ayar (Otomatik Üzerine)", "🎛️ Fine Tuning (Over Auto)")));

        addSlider(tuneCard, Lang.t(this, "Boyut Ölçeği (%)", "Size Scale (%)"), "size_scale_pct", 70, 140, 100);
        addSlider(tuneCard, Lang.t(this, "Dikey Konum Kaydırma (dp)", "Vertical Offset (dp)"), "top_offset_dp", -10, 40, 0);
        addSlider(tuneCard, Lang.t(this, "Yatay Konum Kaydırma (dp)", "Horizontal Offset (dp)"), "x_offset_dp", -60, 60, 0);
        addSlider(tuneCard, Lang.t(this, "Saydamlık (%)", "Opacity (%)"), "alpha_pct", 50, 100, 94);
        addSlider(tuneCard, Lang.t(this, "Otomatik Kapanma (sn)", "Auto Collapse (sec)"), "collapse_sec", 3, 15, 6);

        Button resetBtn = createActionButton(
                Lang.t(this, "↺ Eski Haline Getir (Varsayılana Sıfırla)", "↺ Reset to Default Appearance"), "#334155");
        LinearLayout.LayoutParams rLp = (LinearLayout.LayoutParams) resetBtn.getLayoutParams();
        rLp.topMargin = dp(12);
        resetBtn.setLayoutParams(rLp);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String currentLang = prefs.getString("app_lang", "tr");
                prefs.edit().clear().putString("app_lang", currentLang).apply();
                broadcastRefresh();
                Toast.makeText(MainActivity.this,
                        Lang.t(MainActivity.this, "Görünüm eski haline sıfırlandı", "Reset to default appearance"),
                        Toast.LENGTH_SHORT).show();
                recreate();
            }
        });
        tuneCard.addView(resetBtn);

        root.addView(tuneCard);
        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 200);
            }
        }

        if (Build.VERSION.SDK_INT >= 28) {
            scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    refreshDeviceUI(insets);
                    return insets;
                }
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDeviceUI(null);
    }

    private void broadcastRefresh() {
        Intent i = new Intent(IslandOverlayService.ACTION_REFRESH_PROFILE);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }

    private void refreshDeviceUI(WindowInsets insets) {
        profile = DeviceProfiler.analyze(this, insets);

        StringBuilder sb = new StringBuilder();
        sb.append("• ").append(Lang.t(this, "Cihaz Adı: ", "Device Name: ")).append(profile.deviceName).append("\n");
        sb.append("• ").append(Lang.t(this, "Profil: ", "Profile: ")).append(profile.formFactorLabel).append("\n");
        sb.append("• ").append(Lang.t(this, "Model: ", "Model: ")).append(profile.manufacturer).append(" ").append(profile.model).append("\n");
        sb.append("• ").append(Lang.t(this, "Sistem: ", "System: ")).append(profile.androidVersion).append("\n");
        sb.append("• ").append(Lang.t(this, "Ekran: ", "Display: ")).append(profile.screenWidthPx).append("×").append(profile.screenHeightPx)
                .append(" px (").append(profile.screenWidthDp).append("×").append(profile.screenHeightDp)
                .append(" dp, ").append(profile.densityDpi).append(" dpi, ")
                .append(Math.round(profile.refreshRateHz)).append(" Hz)\n");
        sb.append("• ").append(Lang.t(this, "Donanım: ", "Hardware: ")).append(profile.cpuCores)
                .append(Lang.t(this, " Çekirdek • ", " Cores • "))
                .append(String.format(Locale.US, "%.1f GB RAM", profile.totalRamMb / 1024f));
        deviceInfoText.setText(sb.toString());

        String cutoutDesc = profile.hasCutout
                ? Lang.t(this, "Kamera Çentiği Algılandı (", "Camera Cutout Detected (")
                + profile.cutoutWidthDp + "×" + profile.cutoutHeightDp + " dp)"
                : Lang.t(this, "Çentik Yok / Standart Üst Kenar", "No Cutout / Standard Top Edge");
        sizingInfoText.setText(
                "• " + Lang.t(this, "Durum: ", "Status: ") + cutoutDesc + "\n"
                        + "• " + Lang.t(this, "Kapalı Ada: ", "Collapsed Pill: ") + profile.autoCollapsedWidthDp + " × " + profile.autoCollapsedHeightDp + " dp\n"
                        + "• " + Lang.t(this, "Açık Ada: ", "Expanded Card: ") + profile.autoExpandedWidthDp + " × " + profile.autoExpandedHeightDp + " dp\n"
                        + "• " + Lang.t(this, "Üst Boşluk: ", "Top Margin: ") + profile.autoTopMarginDp + " dp"
        );

        boolean canOverlay = Settings.canDrawOverlays(this);
        boolean canNotif = isNotificationServiceEnabled();
        permStatusText.setText(
                Lang.t(this, "Üstte Gösterme: ", "Overlay: ")
                        + (canOverlay ? Lang.t(this, "✅ Açık", "✅ Granted") : Lang.t(this, "❌ Gerekli", "❌ Required"))
                        + "   |   " + Lang.t(this, "Bildirim: ", "Notifs: ")
                        + (canNotif ? Lang.t(this, "✅ Açık", "✅ On") : Lang.t(this, "⚪ Kapalı", "⚪ Off"))
        );
    }

    private void startIslandService() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this,
                    Lang.t(this, "Lütfen önce Üstte Gösterme iznini verin", "Please grant Overlay Permission first"),
                    Toast.LENGTH_LONG).show();
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            return;
        }
        Intent serviceIntent = new Intent(this, IslandOverlayService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
        Toast.makeText(this,
                Lang.t(this, "Dynamic Island başlatıldı!", "Dynamic Island started!"),
                Toast.LENGTH_SHORT).show();
    }

    private boolean isNotificationServiceEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (flat == null) return false;
        ComponentName cn = new ComponentName(this, IslandNotificationService.class);
        return flat.contains(cn.flattenToString());
    }

    private void addSwitch(LinearLayout parent, String label, final String key, boolean defaultVal) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextColor(Color.parseColor("#E2E8F0"));
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sw.setChecked(prefs.getBoolean(key, defaultVal));
        sw.setPadding(0, dp(6), 0, dp(6));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean(key, isChecked).apply();
                broadcastRefresh();
            }
        });
        parent.addView(sw);
    }

    private void addSlider(LinearLayout parent, final String label, final String key,
                           final int min, int max, int defaultVal) {
        int current = prefs.getInt(key, defaultVal);

        final TextView tv = new TextView(this);
        tv.setText(label + ": " + current);
        tv.setTextColor(Color.parseColor("#CBD5E1"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(0, dp(8), 0, dp(2));
        parent.addView(tv);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(current - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int val = min + progress;
                tv.setText(label + ": " + val);
                prefs.edit().putInt(key, val).apply();
                broadcastRefresh();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        parent.addView(sb);
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        bg.setColor(Color.parseColor("#111622"));
        bg.setStroke(dp(1), Color.parseColor("#1E293B"));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView createCardTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    private Button createActionButton(String text, String hexColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(Color.parseColor(hexColor));
        btn.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        btn.setLayoutParams(lp);
        return btn;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
