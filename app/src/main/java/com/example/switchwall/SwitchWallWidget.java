package com.example.switchwall;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class SwitchWallWidget extends AppWidgetProvider {

    public static final String ACTION_PERSONAL = "WIDGET_PERSONAL_MODE";
    public static final String ACTION_WORK = "WIDGET_WORK_MODE";

    @Override
    public void onUpdate(Context context,
                         AppWidgetManager appWidgetManager,
                         int[] appWidgetIds) {

        for (int id : appWidgetIds) {

            RemoteViews views =
                    new RemoteViews(context.getPackageName(),
                            R.layout.widget_switchwall);

            // ✅ 개인 모드 (Foreground Service)
            Intent pIntent = new Intent(context, WidgetReceiverService.class);
            pIntent.setAction(ACTION_PERSONAL);

            PendingIntent personalPending =
                    PendingIntent.getForegroundService(
                            context,
                            0,
                            pIntent,
                            PendingIntent.FLAG_IMMUTABLE
                    );

            views.setOnClickPendingIntent(
                    R.id.btnWidgetPersonal,
                    personalPending
            );

            // ✅ 업무 모드 (Foreground Service)
            Intent wIntent = new Intent(context, WidgetReceiverService.class);
            wIntent.setAction(ACTION_WORK);

            PendingIntent workPending =
                    PendingIntent.getForegroundService(
                            context,
                            1,
                            wIntent,
                            PendingIntent.FLAG_IMMUTABLE
                    );

            views.setOnClickPendingIntent(
                    R.id.btnWidgetWork,
                    workPending
            );

            appWidgetManager.updateAppWidget(id, views);
        }
    }
}
