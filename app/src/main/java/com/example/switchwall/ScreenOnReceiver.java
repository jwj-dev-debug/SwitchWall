package com.example.switchwall;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class ScreenOnReceiver extends BroadcastReceiver {

    private static final String PREFS_NAME = "switchwall_prefs";
    private static final String KEY_CURRENT_MODE = "current_mode";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {

            // 1) 현재 모드 읽기 (기본값은 개인 모드)
            SharedPreferences prefs =
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            int mode = prefs.getInt(KEY_CURRENT_MODE, ModeActivity.MODE_PERSONAL);
            boolean isPersonal = (mode == ModeActivity.MODE_PERSONAL);

            // 2) 현재 모드 기준으로 다음 사진 적용
            MainActivity.applyModeStatic(context, isPersonal);
        }
    }
}
