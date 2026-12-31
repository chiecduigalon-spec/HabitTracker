package vn.edu.hau.habit;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.util.Calendar;
import java.util.List;

public final class ReminderScheduler {
    private ReminderScheduler() { }

    public static int notificationId(String habitId) {
        int id = habitId == null ? 1 : habitId.hashCode() & 0x7fffffff;
        return id == 0 ? 1 : id;
    }

    public static void schedule(Context context, String habitId, String title, String time,
                                int weekdaysMask, int notificationId) {
        int hour = 7, minute = 0;
        try {
            String[] parts = time.split(":");
            hour = Integer.parseInt(parts[0]);
            minute = Integer.parseInt(parts[1]);
        } catch (Exception ignored) { }

        Calendar first = Calendar.getInstance();
        first.set(Calendar.HOUR_OF_DAY, hour);
        first.set(Calendar.MINUTE, minute);
        first.set(Calendar.SECOND, 0);
        first.set(Calendar.MILLISECOND, 0);
        if (first.getTimeInMillis() <= System.currentTimeMillis()) first.add(Calendar.DAY_OF_YEAR, 1);

        Intent intent = new Intent(context, HabitReminderReceiver.class)
                .putExtra("habit_id", habitId)
                .putExtra("title", title)
                .putExtra("mask", weekdaysMask)
                .putExtra("id", notificationId);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, notificationId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) alarms.setInexactRepeating(AlarmManager.RTC_WAKEUP,
                first.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pendingIntent);
    }

    public static void cancel(Context context, String habitId) {
        int id = notificationId(habitId);
        Intent intent = new Intent(context, HabitReminderReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pendingIntent == null) return;
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms != null) alarms.cancel(pendingIntent);
        pendingIntent.cancel();
    }

    public static void restoreSavedReminders(Context context) {
        DatabaseHelper db = new DatabaseHelper(context);
        try {
            List<DatabaseHelper.ReminderRow> reminders = db.getEnabledReminders();
            for (DatabaseHelper.ReminderRow reminder : reminders) {
                schedule(context, reminder.habitId, reminder.title, reminder.localTime,
                        reminder.weekdaysMask, reminder.notificationId);
            }
        } finally { db.close(); }
    }
}
