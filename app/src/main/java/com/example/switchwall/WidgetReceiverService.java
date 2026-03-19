package com.example.switchwall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.WallpaperManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.content.pm.ServiceInfo;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import java.io.InputStream;

public class WidgetReceiverService extends Service {

    private static final String PREFS_NAME = "switchwall_prefs";

    private static final String CHANNEL_ID = "widget_receiver_channel";
    private static final int NOTIFICATION_ID = 2001;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForegroundNow();   // 무조건 제일 먼저
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (intent != null && intent.getAction() != null) {
                int mode = SwitchWallWidget.ACTION_PERSONAL.equals(intent.getAction())
                        ? ModeActivity.MODE_PERSONAL
                        : ModeActivity.MODE_WORK;

                boolean isPersonal = (mode == ModeActivity.MODE_PERSONAL);

                SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
                prefs.edit().putInt("current_mode", mode).apply();

                Intent overlayIntent = new Intent(this, OverlayControlService.class);
                overlayIntent.putExtra(OverlayControlService.EXTRA_MODE, mode);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(overlayIntent);
                } else {
                    startService(overlayIntent);
                }

                MainActivity.applyModeStatic(getApplicationContext(), isPersonal, 1);
            }
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf(startId);
        }

        return START_NOT_STICKY;
    }

    private void startForegroundNow() {
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("SwitchWall 실행 중")
                .setContentText("배경화면을 적용하고 있습니다.")
                .setSmallIcon(R.drawable.ic_notification)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Widget Receiver Service",
                    NotificationManager.IMPORTANCE_LOW
            );

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void applyNextWallpaper(boolean isPersonal) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        String homeListKey = isPersonal ? "personal_home_uris" : "work_home_uris";
        String lockListKey = isPersonal ? "personal_lock_uris" : "work_lock_uris";

        String homeIndexKey = isPersonal ? "personal_home_index" : "work_home_index";
        String lockIndexKey = isPersonal ? "personal_lock_index" : "work_lock_index";

        Uri homeUri = getNextUri(prefs, homeListKey, homeIndexKey);
        Uri lockUri = getNextUri(prefs, lockListKey, lockIndexKey);

        applyWallpaper(homeUri, lockUri);
    }

    private Uri getNextUri(SharedPreferences prefs, String listKey, String indexKey) {
        String joined = prefs.getString(listKey, "");
        if (joined == null || joined.isEmpty()) return null;

        String[] parts = joined.split("\\|");
        if (parts.length == 0) return null;

        int idx = prefs.getInt(indexKey, 0);
        if (idx < 0 || idx >= parts.length) idx = 0;

        Uri uri = Uri.parse(parts[idx]);

        prefs.edit()
                .putInt(indexKey, (idx + 1) % parts.length)
                .apply();

        return uri;
    }

    private void applyWallpaper(Uri homeUri, Uri lockUri) {
        try {
            WallpaperManager wm = WallpaperManager.getInstance(this);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                if (homeUri != null) {
                    applySingleWallpaper(wm, homeUri, WallpaperManager.FLAG_SYSTEM);
                }

                if (lockUri != null) {
                    applySingleWallpaper(wm, lockUri, WallpaperManager.FLAG_LOCK);
                }
            } else {
                // Android 6 이하에서는 홈/잠금을 분리 지정할 수 없음
                if (homeUri != null) {
                    try (InputStream is = getContentResolver().openInputStream(homeUri)) {
                        if (is != null) {
                            Bitmap bmp = BitmapFactory.decodeStream(is);
                            if (bmp != null) {
                                wm.setBitmap(bmp);
                                bmp.recycle();
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void applySingleWallpaper(WallpaperManager wm, Uri uri, int flag) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) return;

            Bitmap bmp = BitmapFactory.decodeStream(is);
            if (bmp == null) return;

            wm.setBitmap(bmp, null, true, flag);
            bmp.recycle();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}