package com.adnanworld.gloriouspurpose;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.Map;

public final class ReminderReceiver extends BroadcastReceiver {
    static final String PREFS = "gp_doctor_reminders"; // Legacy namespace retained for pending reminder migration.
    static final String CHANNEL = "glorious_purpose_reminders_v1";
    static final String PREFIX = "reminder_";

    @Override public void onReceive(Context context, Intent intent) {
        String id = intent == null ? null : intent.getStringExtra("reminder_id");
        if (id == null || id.trim().isEmpty()) return;
        android.content.SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = prefs.getString(PREFIX + id, null);
        if (raw == null) return;
        try {
            JSONObject item = new JSONObject(raw);
            String title = item.optString("title", "Glorious Purpose reminder");
            String message = item.optString("message", "A scheduled task is due.");
            showNotification(context, id, title, message);
            String repeat = item.optString("repeat", "none");
            if ("daily".equals(repeat) || "weekly".equals(repeat)) {
                long next = nextOccurrence(item.optLong("at", 0L), repeat);
                item.put("at", next);
                prefs.edit().putString(PREFIX + id, item.toString()).apply();
                scheduleAlarm(context, id, next);
            } else {
                prefs.edit().remove(PREFIX + id).apply();
            }
        } catch (Exception ignored) { }
    }

    static void schedule(Context context, String id, String title, String message, long at, String repeat) {
        if (id == null || id.trim().isEmpty() || at <= System.currentTimeMillis()) return;
        String safeRepeat = ("daily".equals(repeat) || "weekly".equals(repeat)) ? repeat : "none";
        try {
            JSONObject item = new JSONObject();
            item.put("id", id);
            item.put("title", title == null || title.trim().isEmpty() ? "Glorious Purpose reminder" : title.substring(0, Math.min(title.length(), 90)));
            item.put("message", message == null || message.trim().isEmpty() ? "A scheduled task is due." : message.substring(0, Math.min(message.length(), 240)));
            item.put("at", at);
            item.put("repeat", safeRepeat);
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PREFIX + id, item.toString()).apply();
            createChannel(context);
            scheduleAlarm(context, id, at);
        } catch (Exception ignored) { }
    }

    static void cancel(Context context, String id) {
        if (id == null || id.trim().isEmpty()) return;
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) {
            PendingIntent pending = pendingIntent(context, id);
            alarms.cancel(pending);
            pending.cancel();
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(PREFIX + id).apply();
    }

    static void rescheduleAll(Context context) {
        Map<String, ?> all = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            if (!entry.getKey().startsWith(PREFIX) || !(entry.getValue() instanceof String)) continue;
            try {
                JSONObject item = new JSONObject((String) entry.getValue());
                String id = item.optString("id", entry.getKey().substring(PREFIX.length()));
                long at = item.optLong("at", 0L);
                String repeat = item.optString("repeat", "none");
                if (("daily".equals(repeat) || "weekly".equals(repeat)) && at <= System.currentTimeMillis()) {
                    at = nextOccurrence(at, repeat);
                    item.put("at", at);
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(entry.getKey(), item.toString()).apply();
                }
                if (at > System.currentTimeMillis()) scheduleAlarm(context, id, at);
                else context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(entry.getKey()).apply();
            } catch (Exception ignored) { }
        }
    }

    private static long nextOccurrence(long previous, String repeat) {
        Calendar base = Calendar.getInstance();
        Calendar previousCal = Calendar.getInstance();
        previousCal.setTimeInMillis(previous > 0 ? previous : base.getTimeInMillis());
        base.set(Calendar.HOUR_OF_DAY, previousCal.get(Calendar.HOUR_OF_DAY));
        base.set(Calendar.MINUTE, previousCal.get(Calendar.MINUTE));
        base.set(Calendar.SECOND, 0);
        base.set(Calendar.MILLISECOND, 0);
        if (!base.after(Calendar.getInstance())) base.add(Calendar.DAY_OF_YEAR, "weekly".equals(repeat) ? 7 : 1);
        return base.getTimeInMillis();
    }

    private static void scheduleAlarm(Context context, String id, long at) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        PendingIntent pending = pendingIntent(context, id);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
        else alarms.set(AlarmManager.RTC_WAKEUP, at, pending);
    }

    private static PendingIntent pendingIntent(Context context, String id) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra("reminder_id", id);
        int requestCode = id.hashCode() & 0x7fffffff;
        return PendingIntent.getBroadcast(context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Glorious Purpose reminders", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Task, learning and prayer reminders scheduled by Glorious Purpose.");
        channel.enableVibration(true);
        channel.setSound(sound, new android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        manager.createNotificationChannel(channel);
    }

    private static void showNotification(Context context, String id, String title, String message) {
        createChannel(context);
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null || !manager.areNotificationsEnabled()) return;
        Intent open = new Intent(context, MainActivity.class);
        PendingIntent content = PendingIntent.getActivity(context, id.hashCode() & 0x7fffffff, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title).setContentText(message)
            .setStyle(new Notification.BigTextStyle().bigText(message))
            .setContentIntent(content).setAutoCancel(true).setShowWhen(true);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)).setDefaults(Notification.DEFAULT_VIBRATE);
        try { manager.notify(id.hashCode() & 0x7fffffff, builder.build()); } catch (SecurityException ignored) { }
    }
}
