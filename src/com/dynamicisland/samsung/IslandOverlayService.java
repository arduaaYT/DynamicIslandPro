package com.dynamicisland.samsung;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class IslandOverlayService extends Service {

    public static final String PREFS_NAME = "dynamic_island_prefs";
    public static final String ACTION_REFRESH_PROFILE = "com.dynamicisland.samsung.REFRESH_PROFILE";
    private static final String CHANNEL_ID = "dynamic_island_channel";

    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private FrameLayout rootContainer;
    private LinearLayout pillContainer;
    private GradientDrawable pillBackground;

    private LinearLayout collapsedRow;
    private View statusDot;
    private TextView collapsedDeviceText;
    private TextView collapsedClockText;
    private TextView collapsedBatteryText;

    private LinearLayout expandedBox;
    private TextView expandedDeviceTitle;
    private TextView expandedSpecSubtitle;
    private TextView expandedLiveStats;
    private TextView expandedNotifBanner;
    private GradientDrawable notifBannerBg;
    private LinearLayout quickActionsRow;
    private TextView settingsBtn;
    private TextView torchBtn;
    private TextView ringerBtn;
    private LinearLayout mediaControlsRow;
    private TextView mediaStatusText;
    private View batteryBarBg;
    private View batteryBarFill;

    private DeviceProfiler.DeviceProfile profile;
    private boolean isExpanded = false;
    private boolean isShowingNotif = false;
    private boolean isTorchOn = false;
    private String lastNotifTitle = "";
    private String lastNotifText = "";
    private String collapsedTickerText = null;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int currentWidthPx;
    private int currentHeightPx;
    private float currentRadiusPx;

    private final Runnable autoCollapseRunnable = new Runnable() {
        @Override
        public void run() {
            if (isExpanded) {
                toggleExpand(false);
            }
        }
    };

    private final Runnable clearTickerRunnable = new Runnable() {
        @Override
        public void run() {
            collapsedTickerText = null;
            updateLiveTelemetry();
        }
    };

    private final Runnable periodicTicker = new Runnable() {
        @Override
        public void run() {
            updateLiveTelemetry();
            handler.postDelayed(this, 2500);
        }
    };

    private final BroadcastReceiver systemReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                updateLiveTelemetry();
            } else if (IslandNotificationService.ACTION_NEW_NOTIFICATION.equals(action)) {
                String pkg = intent.getStringExtra(IslandNotificationService.EXTRA_APP_PKG);
                String title = intent.getStringExtra(IslandNotificationService.EXTRA_TITLE);
                String text = intent.getStringExtra(IslandNotificationService.EXTRA_TEXT);
                boolean isSystem = intent.getBooleanExtra(IslandNotificationService.EXTRA_IS_SYSTEM, false);
                showNotificationInIsland(pkg, title, text, isSystem);
            } else if (ACTION_REFRESH_PROFILE.equals(action)) {
                recalculateAndApplySize();
                updateLiveTelemetry();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundNotification();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        profile = DeviceProfiler.analyze(this, null);

        buildOverlayView();
        attachOverlay();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(IslandNotificationService.ACTION_NEW_NOTIFICATION);
        filter.addAction(ACTION_REFRESH_PROFILE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(systemReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(systemReceiver, filter);
        }

        handler.post(periodicTicker);
    }

    private void startForegroundNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Dynamic Island Service", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }

        Intent openIntent = new Intent(this, MainActivity.class);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent, piFlags);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        builder.setContentTitle(Lang.t(this, "Dynamic Island Aktif", "Dynamic Island Active"))
                .setContentText(Lang.t(this, "Cihaza göre otomatik boyutlandırılıyor", "Auto-sized for your device"))
                .setSmallIcon(R.drawable.ic_island_logo)
                .setContentIntent(pi)
                .setOngoing(true);

        startForeground(101, builder.build());
    }

    private void buildOverlayView() {
        rootContainer = new FrameLayout(this);
        rootContainer.setClipChildren(false);
        rootContainer.setClipToPadding(false);

        if (Build.VERSION.SDK_INT >= 28) {
            rootContainer.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    profile = DeviceProfiler.analyze(IslandOverlayService.this, insets);
                    recalculateAndApplySize();
                    return insets;
                }
            });
        }

        pillContainer = new LinearLayout(this);
        pillContainer.setOrientation(LinearLayout.VERTICAL);
        pillContainer.setGravity(Gravity.CENTER);

        pillBackground = new GradientDrawable();
        pillBackground.setColor(Color.parseColor("#EE05070A"));
        pillBackground.setStroke(dp(1), Color.parseColor("#3338BDF8"));
        pillContainer.setBackground(pillBackground);

        collapsedRow = new LinearLayout(this);
        collapsedRow.setOrientation(LinearLayout.HORIZONTAL);
        collapsedRow.setGravity(Gravity.CENTER_VERTICAL);
        collapsedRow.setPadding(dp(12), dp(4), dp(12), dp(4));

        statusDot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.parseColor("#38BDF8"));
        statusDot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.setMarginEnd(dp(8));
        collapsedRow.addView(statusDot, dotLp);

        collapsedDeviceText = new TextView(this);
        collapsedDeviceText.setTextColor(Color.WHITE);
        collapsedDeviceText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        collapsedDeviceText.setTypeface(Typeface.DEFAULT_BOLD);
        collapsedDeviceText.setSingleLine(true);
        collapsedDeviceText.setEllipsize(TextUtils.TruncateAt.END);
        collapsedRow.addView(collapsedDeviceText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        collapsedClockText = new TextView(this);
        collapsedClockText.setTextColor(Color.parseColor("#CBD5E1"));
        collapsedClockText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        collapsedClockText.setTypeface(Typeface.DEFAULT_BOLD);
        collapsedClockText.setSingleLine(true);
        collapsedClockText.setVisibility(View.GONE);
        LinearLayout.LayoutParams clkLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clkLp.setMarginStart(dp(6));
        collapsedRow.addView(collapsedClockText, clkLp);

        collapsedBatteryText = new TextView(this);
        collapsedBatteryText.setTextColor(Color.parseColor("#4ADE80"));
        collapsedBatteryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        collapsedBatteryText.setTypeface(Typeface.DEFAULT_BOLD);
        collapsedBatteryText.setSingleLine(true);
        LinearLayout.LayoutParams batLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        batLp.setMarginStart(dp(8));
        collapsedRow.addView(collapsedBatteryText, batLp);

        pillContainer.addView(collapsedRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        expandedBox = new LinearLayout(this);
        expandedBox.setOrientation(LinearLayout.VERTICAL);
        expandedBox.setPadding(dp(16), dp(12), dp(16), dp(10));
        expandedBox.setVisibility(View.GONE);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        expandedDeviceTitle = new TextView(this);
        expandedDeviceTitle.setTextColor(Color.WHITE);
        expandedDeviceTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        expandedDeviceTitle.setTypeface(Typeface.DEFAULT_BOLD);
        expandedDeviceTitle.setSingleLine(true);
        expandedDeviceTitle.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(expandedDeviceTitle);

        expandedSpecSubtitle = new TextView(this);
        expandedSpecSubtitle.setTextColor(Color.parseColor("#94A3B8"));
        expandedSpecSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        expandedSpecSubtitle.setSingleLine(true);
        expandedSpecSubtitle.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(expandedSpecSubtitle);

        headerRow.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        settingsBtn = new TextView(this);
        settingsBtn.setText(Lang.t(this, "Ayarlar", "Settings"));
        settingsBtn.setTextColor(Color.parseColor("#38BDF8"));
        settingsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        settingsBtn.setTypeface(Typeface.DEFAULT_BOLD);
        settingsBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setCornerRadius(dp(12));
        btnBg.setColor(Color.parseColor("#1E293B"));
        settingsBtn.setBackground(btnBg);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(IslandOverlayService.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                toggleExpand(false);
            }
        });
        headerRow.addView(settingsBtn);

        expandedBox.addView(headerRow);

        expandedLiveStats = new TextView(this);
        expandedLiveStats.setTextColor(Color.parseColor("#E2E8F0"));
        expandedLiveStats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        expandedLiveStats.setPadding(0, dp(6), 0, dp(6));
        expandedBox.addView(expandedLiveStats);

        expandedNotifBanner = new TextView(this);
        expandedNotifBanner.setTextColor(Color.parseColor("#FDE047"));
        expandedNotifBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        expandedNotifBanner.setMaxLines(2);
        expandedNotifBanner.setEllipsize(TextUtils.TruncateAt.END);
        expandedNotifBanner.setVisibility(View.GONE);
        notifBannerBg = new GradientDrawable();
        notifBannerBg.setCornerRadius(dp(10));
        notifBannerBg.setColor(Color.parseColor("#1E1B4B"));
        expandedNotifBanner.setBackground(notifBannerBg);
        expandedNotifBanner.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams nbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nbLp.bottomMargin = dp(6);
        expandedBox.addView(expandedNotifBanner, nbLp);

        quickActionsRow = new LinearLayout(this);
        quickActionsRow.setOrientation(LinearLayout.HORIZONTAL);
        quickActionsRow.setPadding(0, 0, 0, dp(6));

        torchBtn = createQuickChip(Lang.t(this, "🔦 Fener", "🔦 Torch"));
        torchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTorch();
                resetAutoCollapse();
            }
        });
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMarginEnd(dp(6));
        quickActionsRow.addView(torchBtn, tLp);

        ringerBtn = createQuickChip(Lang.t(this, "🔔 Sesli", "🔔 Sound"));
        ringerBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleRingerMode();
                resetAutoCollapse();
            }
        });
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        quickActionsRow.addView(ringerBtn, rLp);

        expandedBox.addView(quickActionsRow);

        mediaControlsRow = new LinearLayout(this);
        mediaControlsRow.setOrientation(LinearLayout.HORIZONTAL);
        mediaControlsRow.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable mediaBg = new GradientDrawable();
        mediaBg.setCornerRadius(dp(14));
        mediaBg.setColor(Color.parseColor("#111827"));
        mediaControlsRow.setBackground(mediaBg);
        mediaControlsRow.setPadding(dp(10), dp(5), dp(10), dp(5));

        mediaStatusText = new TextView(this);
        mediaStatusText.setTextColor(Color.parseColor("#CBD5E1"));
        mediaStatusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        mediaStatusText.setSingleLine(true);
        mediaControlsRow.addView(mediaStatusText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        mediaControlsRow.addView(createMediaButton("⏮", KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        mediaControlsRow.addView(createMediaButton("⏯", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        mediaControlsRow.addView(createMediaButton("⏭", KeyEvent.KEYCODE_MEDIA_NEXT));

        expandedBox.addView(mediaControlsRow);

        FrameLayout barFrame = new FrameLayout(this);
        LinearLayout.LayoutParams bfLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(3));
        bfLp.topMargin = dp(6);
        barFrame.setLayoutParams(bfLp);

        batteryBarBg = barFrame;
        GradientDrawable bgTrack = new GradientDrawable();
        bgTrack.setCornerRadius(dp(2));
        bgTrack.setColor(Color.parseColor("#1E293B"));
        barFrame.setBackground(bgTrack);

        batteryBarFill = new View(this);
        GradientDrawable fillTrack = new GradientDrawable();
        fillTrack.setCornerRadius(dp(2));
        fillTrack.setColor(Color.parseColor("#4ADE80"));
        batteryBarFill.setBackground(fillTrack);
        barFrame.addView(batteryBarFill, new FrameLayout.LayoutParams(dp(40), FrameLayout.LayoutParams.MATCH_PARENT));
        barFrame.setVisibility(View.GONE);
        expandedBox.addView(barFrame);

        pillContainer.addView(expandedBox, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        pillContainer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                if (prefs.getBoolean("haptic_feedback", true)) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                }
                toggleExpand(!isExpanded);
            }
        });
        pillContainer.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                Intent i = new Intent(IslandOverlayService.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return true;
            }
        });

        rootContainer.addView(pillContainer);
    }

    private TextView createQuickChip(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(5), dp(8), dp(5));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(Color.parseColor("#1E293B"));
        tv.setBackground(bg);
        return tv;
    }

    private void toggleTorch() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (hasFlash != null && hasFlash) {
                    isTorchOn = !isTorchOn;
                    cm.setTorchMode(id, isTorchOn);
                    updateTorchLabel();
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private void updateTorchLabel() {
        torchBtn.setText(isTorchOn
                ? Lang.t(this, "🔦 Fener: Açık", "🔦 Torch: On")
                : Lang.t(this, "🔦 Fener", "🔦 Torch"));
        GradientDrawable bg = (GradientDrawable) torchBtn.getBackground();
        bg.setColor(Color.parseColor(isTorchOn ? "#0284C7" : "#1E293B"));
    }

    private void cycleRingerMode() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int mode = am.getRingerMode();
            int next = (mode == AudioManager.RINGER_MODE_NORMAL)
                    ? AudioManager.RINGER_MODE_VIBRATE
                    : (mode == AudioManager.RINGER_MODE_VIBRATE ? AudioManager.RINGER_MODE_SILENT : AudioManager.RINGER_MODE_NORMAL);
            am.setRingerMode(next);
            updateRingerLabel(am);
        } catch (Exception ignored) {}
    }

    private void updateRingerLabel(AudioManager am) {
        if (am == null) return;
        int mode = am.getRingerMode();
        if (mode == AudioManager.RINGER_MODE_SILENT) {
            ringerBtn.setText(Lang.t(this, "🔇 Sessiz", "🔇 Silent"));
        } else if (mode == AudioManager.RINGER_MODE_VIBRATE) {
            ringerBtn.setText(Lang.t(this, "📳 Titreşim", "📳 Vibrate"));
        } else {
            ringerBtn.setText(Lang.t(this, "🔔 Sesli", "🔔 Sound"));
        }
    }

    private TextView createMediaButton(String label, final int keyCode) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setPadding(dp(10), dp(2), dp(10), dp(2));
        tv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMediaKey(keyCode);
                resetAutoCollapse();
            }
        });
        return tv;
    }

    private void sendMediaKey(int keyCode) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        long now = SystemClock.uptimeMillis();
        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
    }

    private void attachOverlay() {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        layoutParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;

        recalculateAndApplySize();
        windowManager.addView(rootContainer, layoutParams);
        updateLiveTelemetry();
    }

    private int computeExpandedHeightDp(SharedPreferences prefs) {
        int h = 112;
        if (prefs.getBoolean("ui_quick_actions", true)) h += 36;
        if (prefs.getBoolean("ui_media_controls", true)) h += 36;
        if (prefs.getBoolean("ui_battery_bar", false)) h += 10;
        if (isShowingNotif) {
            h += prefs.getBoolean("notif_compact_mode", false) ? 26 : 38;
        }
        return Math.max(120, h);
    }

    private void recalculateAndApplySize() {
        if (profile == null || layoutParams == null) return;
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        float scalePct = prefs.getInt("size_scale_pct", 100) / 100f;
        int extraTopDp = prefs.getInt("top_offset_dp", 0);
        int extraXOffsetDp = prefs.getInt("x_offset_dp", 0);
        int alphaPct = prefs.getInt("alpha_pct", 94);
        boolean showBorder = prefs.getBoolean("show_border", true);
        boolean glassGlow = prefs.getBoolean("ui_glass_glow", false);

        int bgAlpha = Math.round(255 * (alphaPct / 100f));
        if (glassGlow) {
            pillBackground.setColor(Color.argb(bgAlpha, 12, 18, 30));
            pillBackground.setStroke(showBorder ? dp(1) : 0, Color.parseColor("#8838BDF8"));
            if (Build.VERSION.SDK_INT >= 28) {
                pillContainer.setElevation(dp(8));
            }
        } else {
            pillBackground.setColor(Color.argb(bgAlpha, 6, 8, 12));
            pillBackground.setStroke(showBorder ? dp(1) : 0, Color.parseColor("#3338BDF8"));
            if (Build.VERSION.SDK_INT >= 28) {
                pillContainer.setElevation(0);
            }
        }

        int expandedH = computeExpandedHeightDp(prefs);
        int targetWDp = isExpanded
                ? Math.round(profile.autoExpandedWidthDp * scalePct)
                : Math.round(profile.autoCollapsedWidthDp * scalePct);
        int targetHDp = isExpanded ? expandedH : profile.autoCollapsedHeightDp;

        currentWidthPx = dp(targetWDp);
        currentHeightPx = dp(targetHDp);
        currentRadiusPx = isExpanded ? dp(24) : currentHeightPx / 2f;
        pillBackground.setCornerRadius(currentRadiusPx);

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pillContainer.getLayoutParams();
        lp.width = currentWidthPx;
        lp.height = currentHeightPx;
        pillContainer.setLayoutParams(lp);

        layoutParams.y = dp(profile.autoTopMarginDp + extraTopDp);
        layoutParams.x = dp(profile.cutoutCenterOffsetDp + extraXOffsetDp);

        try {
            windowManager.updateViewLayout(rootContainer, layoutParams);
        } catch (Exception ignored) {}
    }

    private void toggleExpand(boolean expand) {
        isExpanded = expand;
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        float scalePct = prefs.getInt("size_scale_pct", 100) / 100f;

        final int startW = currentWidthPx;
        final int startH = currentHeightPx;
        final float startR = currentRadiusPx;

        int expandedH = computeExpandedHeightDp(prefs);
        final int endW = dp(expand
                ? Math.round(profile.autoExpandedWidthDp * scalePct)
                : Math.round(profile.autoCollapsedWidthDp * scalePct));
        final int endH = dp(expand ? expandedH : profile.autoCollapsedHeightDp);
        final float endR = expand ? dp(24) : endH / 2f;

        collapsedRow.setVisibility(expand ? View.GONE : View.VISIBLE);
        expandedBox.setVisibility(expand ? View.VISIBLE : View.GONE);

        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(300);
        anim.setInterpolator(new OvershootInterpolator(1.08f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                currentWidthPx = Math.round(startW + (endW - startW) * f);
                currentHeightPx = Math.round(startH + (endH - startH) * f);
                currentRadiusPx = startR + (endR - startR) * f;

                pillBackground.setCornerRadius(currentRadiusPx);
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pillContainer.getLayoutParams();
                lp.width = currentWidthPx;
                lp.height = currentHeightPx;
                pillContainer.setLayoutParams(lp);
            }
        });
        anim.start();

        updateLiveTelemetry();
        if (expand) {
            resetAutoCollapse();
        } else {
            handler.removeCallbacks(autoCollapseRunnable);
            isShowingNotif = false;
            expandedNotifBanner.setVisibility(View.GONE);
        }
    }

    private void resetAutoCollapse() {
        handler.removeCallbacks(autoCollapseRunnable);
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int delaySec = prefs.getInt("collapse_sec", 6);
        handler.postDelayed(autoCollapseRunnable, delaySec * 1000L);
    }

    private void showNotificationInIsland(String pkg, String title, String text, boolean isSystem) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        if (!prefs.getBoolean("notif_enabled", true)) return;
        if (isSystem && prefs.getBoolean("notif_filter_system", true)) return;

        if (prefs.getBoolean("notif_respect_dnd", true)) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) {
                return;
            }
        }

        String appName = pkg;
        try {
            PackageManager pm = getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            if (label != null) appName = label.toString();
        } catch (Exception ignored) {}

        lastNotifTitle = appName + (title.isEmpty() ? "" : " • " + title);
        lastNotifText = text;
        isShowingNotif = true;

        boolean compact = prefs.getBoolean("notif_compact_mode", false);
        expandedNotifBanner.setMaxLines(compact ? 1 : 2);
        expandedNotifBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, compact ? 10f : 11f);
        expandedNotifBanner.setPadding(dp(8), dp(compact ? 2 : 4), dp(8), dp(compact ? 2 : 4));
        expandedNotifBanner.setText("🔔 " + lastNotifTitle + (lastNotifText.isEmpty() ? "" : ": " + lastNotifText));
        expandedNotifBanner.setVisibility(View.VISIBLE);

        if (prefs.getBoolean("notif_auto_expand", true)) {
            if (!isExpanded) {
                toggleExpand(true);
            } else {
                recalculateAndApplySize();
                resetAutoCollapse();
            }
        } else {
            collapsedTickerText = "🔔 " + lastNotifTitle;
            handler.removeCallbacks(clearTickerRunnable);
            handler.postDelayed(clearTickerRunnable, 4000L);
            updateLiveTelemetry();
        }
    }

    private void updateLiveTelemetry() {
        if (profile == null) return;
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        settingsBtn.setText(Lang.t(this, "Ayarlar", "Settings"));
        updateTorchLabel();

        boolean showDot = prefs.getBoolean("show_dot", true);
        boolean showDeviceName = prefs.getBoolean("show_device_name", true);
        boolean showBattery = prefs.getBoolean("show_battery", true);
        boolean showClockCollapsed = prefs.getBoolean("show_clock_collapsed", false);
        boolean showQuickActions = prefs.getBoolean("ui_quick_actions", true);
        boolean showMediaControls = prefs.getBoolean("ui_media_controls", true);
        boolean showBatteryBar = prefs.getBoolean("ui_battery_bar", false);

        statusDot.setVisibility(showDot ? View.VISIBLE : View.GONE);
        collapsedDeviceText.setVisibility((showDeviceName || collapsedTickerText != null) ? View.VISIBLE : View.GONE);
        collapsedBatteryText.setVisibility(showBattery ? View.VISIBLE : View.GONE);
        collapsedClockText.setVisibility(showClockCollapsed ? View.VISIBLE : View.GONE);

        quickActionsRow.setVisibility(showQuickActions ? View.VISIBLE : View.GONE);
        mediaControlsRow.setVisibility(showMediaControls ? View.VISIBLE : View.GONE);
        batteryBarBg.setVisibility(showBatteryBar ? View.VISIBLE : View.GONE);

        Intent batIntent = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = -1;
        boolean charging = false;
        if (batIntent != null) {
            int rawLevel = batIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (rawLevel >= 0 && scale > 0) {
                level = Math.round((rawLevel * 100f) / scale);
            }
            int status = batIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            charging = (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
        }

        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        boolean musicPlaying = am != null && am.isMusicActive();
        updateRingerLabel(am);

        String timeStr = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        collapsedClockText.setText(timeStr);

        if (collapsedTickerText != null) {
            collapsedDeviceText.setText(collapsedTickerText);
        } else {
            collapsedDeviceText.setText((musicPlaying ? "♪ " : "") + profile.deviceName);
        }
        collapsedDeviceText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * profile.autoFontScale);

        String batStr = (level >= 0 ? level + "%" : "--%") + (charging ? " ⚡" : "");
        collapsedBatteryText.setText(batStr);
        int batColor = charging ? Color.parseColor("#38BDF8")
                : (level >= 0 && level <= 20 ? Color.parseColor("#F87171") : Color.parseColor("#4ADE80"));
        collapsedBatteryText.setTextColor(batColor);

        if (showBatteryBar && level >= 0 && currentWidthPx > dp(32)) {
            int trackW = currentWidthPx - dp(32);
            FrameLayout.LayoutParams fillLp = (FrameLayout.LayoutParams) batteryBarFill.getLayoutParams();
            fillLp.width = Math.max(dp(4), Math.round(trackW * (level / 100f)));
            batteryBarFill.setLayoutParams(fillLp);
            ((GradientDrawable) batteryBarFill.getBackground()).setColor(batColor);
        }

        GradientDrawable dotBg = (GradientDrawable) statusDot.getBackground();
        if (musicPlaying) {
            dotBg.setColor(Color.parseColor("#A855F7"));
        } else if (profile.isSamsung) {
            dotBg.setColor(Color.parseColor("#38BDF8"));
        } else {
            dotBg.setColor(Color.parseColor("#22C55E"));
        }

        expandedDeviceTitle.setText(profile.deviceName);
        expandedSpecSubtitle.setText(
                profile.formFactorLabel + " • " + profile.screenWidthDp + "×" + profile.screenHeightDp + "dp • "
                        + Math.round(profile.refreshRateHz) + "Hz"
        );

        int freeRamMb = profile.availRamMb;
        try {
            ActivityManager actMgr = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (actMgr != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                actMgr.getMemoryInfo(mi);
                freeRamMb = (int) (mi.availMem / (1024L * 1024L));
            }
        } catch (Exception ignored) {}

        String storageStr = "";
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            long availGb = sf.getAvailableBytes() / (1024L * 1024L * 1024L);
            storageStr = "   💿 " + availGb + Lang.t(this, "GB Boş", "GB Free");
        } catch (Exception ignored) {}

        expandedLiveStats.setText(
                "🕒 " + timeStr + "   🔋 " + batStr
                        + "   💾 " + String.format(Locale.US, "%.1f/%.1fGB", freeRamMb / 1024f, profile.totalRamMb / 1024f)
                        + storageStr
        );

        mediaStatusText.setText(musicPlaying
                ? Lang.t(this, "🎵 Medya Çalıyor", "🎵 Playing")
                : Lang.t(this, "🎵 Medya Kontrolü", "🎵 Media"));
        if (!isShowingNotif) {
            expandedNotifBanner.setVisibility(View.GONE);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        profile = DeviceProfiler.analyze(this, null);
        recalculateAndApplySize();
        updateLiveTelemetry();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        try {
            unregisterReceiver(systemReceiver);
        } catch (Exception ignored) {}
        if (rootContainer != null && windowManager != null) {
            try {
                windowManager.removeView(rootContainer);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
