package com.adnanworld.gloriouspurpose;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class DailyNotificationBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent != null && (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())
                || Intent.ACTION_TIME_CHANGED.equals(intent.getAction())
                || Intent.ACTION_TIMEZONE_CHANGED.equals(intent.getAction()))) {
            DailyNotificationReceiver.schedule(context);
            ReminderReceiver.rescheduleAll(context);
        }
    }
}
