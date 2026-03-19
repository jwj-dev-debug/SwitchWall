package com.example.switchwall;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

public class SwitchWallApp extends Application implements Application.ActivityLifecycleCallbacks {

    private static volatile boolean appVisible = false;

    private int startedCount = 0;
    private boolean changingConfigurations = false;

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }

    public static boolean isAppVisible() {
        return appVisible;
    }

    @Override
    public void onActivityStarted(Activity activity) {
        startedCount++;
        appVisible = true;
    }

    @Override
    public void onActivityStopped(Activity activity) {
        changingConfigurations = activity.isChangingConfigurations();
        startedCount--;

        if (startedCount <= 0 && !changingConfigurations) {
            startedCount = 0;
            appVisible = false;
        }
    }

    @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) {}
    @Override public void onActivityResumed(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}