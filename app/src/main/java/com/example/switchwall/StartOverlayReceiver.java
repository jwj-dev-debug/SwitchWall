package com.example.switchwall;

import android.Manifest;
import android.app.AppOpsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.ContextCompat;

public class StartOverlayReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {

        // 1) 오버레이 권한 없으면 시작하지 않음 (어차피 띄울 수 없음)
        if (!canDrawOverlays(context)) return;

        // 2) 홈 판별(Usage Access) 쓸 거면 권한 없을 때도 시작 안 하는 게 안정적
        //    (원하면 이 줄은 주석 처리 가능. 대신 홈 제한 기능이 불안정해질 수 있음)
        if (!hasUsageAccess(context)) return;

        Intent svc = new Intent(context, OverlayControlService.class);

        // 3) Android 13+ : 알림 권한 없으면 foreground 시작하면 크래시 날 수 있어서 시작하지 않음
        if (Build.VERSION.SDK_INT >= 33) {
            int perm = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS);
            if (perm != PackageManager.PERMISSION_GRANTED) {
                return;
            }
        }

        // 4) 서비스 시작
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(svc);
            } else {
                context.startService(svc);
            }
        } catch (Exception ignored) {
        }
    }

    private boolean canDrawOverlays(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(context);
        }
        return true;
    }

    // Usage Access 권한 체크 (PACKAGE_USAGE_STATS는 설정에서 사용자가 켜야 함)
    private boolean hasUsageAccess(Context context) {
        try {
            AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            int mode;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mode = appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        context.getPackageName()
                );
            } else {
                mode = appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        context.getPackageName()
                );
            }
            return (mode == AppOpsManager.MODE_ALLOWED);
        } catch (Exception e) {
            return false;
        }
    }
}
