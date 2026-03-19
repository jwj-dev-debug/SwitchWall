package com.example.switchwall;

import android.app.AppOpsManager;
import android.app.Service;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import java.util.List;

public class OverlayControlService extends Service {

    private static final String TAG = "SwitchWallOverlay";
    private static final String PREFS_NAME = "switchwall_prefs";
    private static final String KEY_CURRENT_MODE = "current_mode";

    private static final int NOTI_ID = 1001;
    private static final long STATE_CHECK_INTERVAL_MS = 400;
    private static final long OVERLAY_FLASH_DURATION_MS = 300;
    private static final int NON_HOME_REMOVE_THRESHOLD = 3;

    private static final long HOME_STABLE_GRACE_MS = 2500;
    private static final int UNKNOWN_TOP_PACKAGE_THRESHOLD = 6;

    private int unknownTopPackageCount = 0;
    private volatile Integer pendingDirection = null;
    private volatile long lastHomeDetectedTime = 0L;
    public static final String EXTRA_MODE = "extra_mode";
    private WindowManager wm;
    private View overlayView;
    private WindowManager.LayoutParams lp;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile int currentMode = ModeActivity.MODE_PERSONAL;
    private int nonHomeCount = 0;

    // 현재 실행 중 1개 + 마지막 입력 1개
    private final Object applyLock = new Object();
    private volatile boolean isApplying = false;

    private final Runnable stateChecker = new Runnable() {
        @Override
        public void run() {
            try {
                boolean usageGranted = hasUsageStatsPermission();
                String topPackage = usageGranted ? getTopPackageName() : null;
                boolean isAppVisible = getPackageName().equals(topPackage) || SwitchWallApp.isAppVisible();

                boolean topUnknown = usageGranted && topPackage == null;
                boolean rawHome = usageGranted && !topUnknown && isCurrentAppHomeLauncher(topPackage);

                if (rawHome) {
                    lastHomeDetectedTime = System.currentTimeMillis();
                    unknownTopPackageCount = 0;
                } else if (topUnknown) {
                    unknownTopPackageCount++;
                } else {
                    unknownTopPackageCount = 0;
                }

                boolean isHome = rawHome;

                Log.d(TAG, "stateChecker usageGranted=" + usageGranted
                        + ", isAppVisible=" + isAppVisible
                        + ", isHome=" + isHome
                        + ", isApplying=" + isApplying
                        + ", pending=" + pendingDirection
                        + ", topUnknown=" + topUnknown
                        + ", unknownTopPackageCount=" + unknownTopPackageCount
                        + ", overlayExists=" + (overlayView != null));

                if (!usageGranted) {
                    removeOverlayIfNeeded();

                } else if (isAppVisible) {
                    nonHomeCount = NON_HOME_REMOVE_THRESHOLD;
                    removeOverlayIfNeeded();

                } else if (isHome) {
                    nonHomeCount = 0;
                    showOverlayIfNeeded();

                } else {
                    nonHomeCount++;
                    if (nonHomeCount >= NON_HOME_REMOVE_THRESHOLD) {
                        removeOverlayIfNeeded();
                    }
                }

            } catch (Exception e) {
                Log.e(TAG, "stateChecker error", e);
            } finally {
                handler.postDelayed(this, STATE_CHECK_INTERVAL_MS);
            }
        }
    };

    private final Runnable hideOverlayRunnable = new Runnable() {
        @Override
        public void run() {
            if (overlayView != null) {
                overlayView.setBackgroundColor(0x00000000);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        tryStartForegroundSafely();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        if (intent != null && intent.hasExtra(EXTRA_MODE)) {
            currentMode = intent.getIntExtra(EXTRA_MODE, ModeActivity.MODE_PERSONAL);
            prefs.edit().putInt(KEY_CURRENT_MODE, currentMode).apply();
            Log.d(TAG, "service currentMode updated = " + currentMode);
        } else {
            currentMode = prefs.getInt(KEY_CURRENT_MODE, ModeActivity.MODE_PERSONAL);
            Log.d(TAG, "service currentMode from prefs = " + currentMode);
        }

        if (!hasOverlayPermission()) {
            Log.e(TAG, "Overlay permission not granted");
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!hasUsageStatsPermission()) {
            Log.e(TAG, "Usage access not granted");
            removeOverlayIfNeeded();
            stopSelf();
            return START_NOT_STICKY;
        }

        startStateChecker();
        return START_STICKY;
    }

    private boolean hasOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    private boolean hasUsageStatsPermission() {
        try {
            AppOpsManager appOps = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            if (appOps == null) return false;

            int mode;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mode = appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        getPackageName()
                );
            } else {
                mode = appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        getPackageName()
                );
            }

            return mode == AppOpsManager.MODE_ALLOWED;

        } catch (Exception e) {
            Log.e(TAG, "hasUsageStatsPermission failed", e);
            return false;
        }
    }

    private void tryStartForegroundSafely() {
        try {
            startForeground(NOTI_ID, NotificationUtil.create(this));
        } catch (Exception e) {
            Log.e(TAG, "startForeground failed", e);
            stopSelf();
        }
    }

    private void showOverlayIfNeeded() {
        try {
            String topPackage = getTopPackageName();
            if (getPackageName().equals(topPackage) || SwitchWallApp.isAppVisible()) return;

            if (wm == null) {
                wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            }

            if (overlayView != null) return;

            overlayView = new View(this);
            overlayView.setBackgroundColor(0x00000000);
            overlayView.setClickable(true);
            overlayView.setFocusable(false);
            overlayView.setFocusableInTouchMode(false);

            int type = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;

            lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    getOverlayHeightPx(),
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT
            );
            lp.gravity = Gravity.TOP;

            overlayView.setOnTouchListener((v, e) -> {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        return true;

                    case MotionEvent.ACTION_UP:
                        flashOverlay();

                        if (SwitchWallApp.isAppVisible()) return true;

                        boolean isLeft = e.getX() < v.getWidth() / 2f;
                        int direction = isLeft ? -1 : 1;

                        Log.d(TAG, "touch direction=" + direction);
                        requestApply(direction);
                        return true;
                }
                return true;
            });

            wm.addView(overlayView, lp);
            Log.d(TAG, "overlay added");

        } catch (Exception e) {
            Log.e(TAG, "showOverlayIfNeeded failed", e);
        }
    }

    private void removeOverlayIfNeeded() {
        if (wm != null && overlayView != null) {
            try {
                wm.removeViewImmediate(overlayView);
                Log.d(TAG, "overlay removed");
            } catch (Exception e) {
                Log.e(TAG, "removeOverlayIfNeeded failed", e);
            }
            overlayView = null;
            lp = null;
        }
    }

    private void requestApply(int direction) {
        synchronized (applyLock) {
            if (isApplying) {
                pendingDirection = direction;
                Log.d(TAG, "busy -> pendingDirection=" + direction);
                return;
            }
            isApplying = true;
        }

        startApply(direction);
    }

    private void startApply(int direction) {
        final int mode = currentMode;
        final boolean isPersonal = (mode == ModeActivity.MODE_PERSONAL);

        Log.d(TAG, "apply start, direction=" + direction + ", mode=" + mode);

        new Thread(() -> {
            try {
                MainActivity.applyModeStatic(
                        getApplicationContext(),
                        isPersonal,
                        direction
                );
                Log.d(TAG, "apply end, direction=" + direction);
            } catch (Exception e) {
                Log.e(TAG, "applyModeStatic failed", e);
            } finally {
                onApplyFinished();
            }
        }).start();
    }
    private void onApplyFinished() {
        Integer nextDirection;

        synchronized (applyLock) {
            if (pendingDirection != null) {
                nextDirection = pendingDirection;
                pendingDirection = null;
                Log.d(TAG, "run pending direction=" + nextDirection);
            } else {
                isApplying = false;
                Log.d(TAG, "apply finished");
                return;
            }
        }

        startApply(nextDirection);
    }

    private void flashOverlay() {
        if (overlayView == null) return;

        handler.removeCallbacks(hideOverlayRunnable);
        overlayView.setBackgroundColor(0x330000FF);
        handler.postDelayed(hideOverlayRunnable, OVERLAY_FLASH_DURATION_MS);
    }

    private void startStateChecker() {
        handler.removeCallbacks(stateChecker);
        handler.post(stateChecker);
    }

    private boolean isCurrentAppHomeLauncher(String topPackage) {
        if (topPackage == null) {
            Log.d(TAG, "isCurrentAppHomeLauncher: topPackage=null");
            return false;
        }

        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);

        ResolveInfo resolveInfo = getPackageManager()
                .resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY);

        if (resolveInfo == null || resolveInfo.activityInfo == null) {
            Log.d(TAG, "isCurrentAppHomeLauncher: resolveInfo null");
            return false;
        }

        String homePackage = resolveInfo.activityInfo.packageName;
        Log.d(TAG, "topPackage=" + topPackage + ", homePackage=" + homePackage);

        return topPackage.equals(homePackage);
    }

    private String getTopPackageName() {
        try {
            UsageStatsManager usm =
                    (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            if (usm == null) {
                Log.d(TAG, "getTopPackageName: UsageStatsManager null");
                return null;
            }

            long end = System.currentTimeMillis();
            long begin = end - 10000;

            List<UsageStats> stats =
                    usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, begin, end);

            if (stats == null || stats.isEmpty()) {
                Log.d(TAG, "getTopPackageName: queryUsageStats empty");
                return null;
            }

            UsageStats latest = null;
            String myPackage = getPackageName();

            for (UsageStats s : stats) {
                if (s == null) continue;

                String pkg = s.getPackageName();
                if (pkg == null) continue;

                // 자기 앱은 제외
                if (pkg.equals(myPackage)) continue;

                if (latest == null || s.getLastTimeUsed() > latest.getLastTimeUsed()) {
                    latest = s;
                }
            }

            String pkg = (latest != null) ? latest.getPackageName() : null;
            Log.d(TAG, "topPackage=" + pkg);
            return pkg;

        } catch (Exception e) {
            Log.e(TAG, "getTopPackageName failed", e);
            return null;
        }
    }

    private int getOverlayHeightPx() {
        int statusBarHeight = 0;
        int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            statusBarHeight = getResources().getDimensionPixelSize(resourceId);
        }

        return statusBarHeight + dpToPx(40);
    }

    private int dpToPx(int dp) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.round(dp * dm.density);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        handler.removeCallbacksAndMessages(null);
        removeOverlayIfNeeded();

        try {
            stopForeground(true);
        } catch (Exception ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}