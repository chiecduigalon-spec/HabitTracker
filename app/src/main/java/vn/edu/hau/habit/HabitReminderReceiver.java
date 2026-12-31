package vn.edu.hau.habit;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.Calendar;

public class HabitReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL = "habit_reminders";

    @Override public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            ReminderScheduler.restoreSavedReminders(context);
            return;
        }

        String habitId = intent.getStringExtra("habit_id");
        if (habitId != null) {
            DatabaseHelper db = new DatabaseHelper(context);
            boolean enabled;
            String owner;
            try { enabled = db.hasEnabledReminder(habitId); owner = db.getHabitUserId(habitId); }
            finally { db.close(); }
            if (!enabled) return;
            if (owner != null && !context.getSharedPreferences("account_settings", Context.MODE_PRIVATE)
                    .getBoolean("reminders_enabled_" + owner, true)) return;
        }

        int mask = intent.getIntExtra("mask", 127);
        int dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        int bit = 1 << (dow == Calendar.SUNDAY ? 6 : dow - 2);
        if ((mask & bit) == 0) return;

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Nhắc thói quen", NotificationManager.IMPORTANCE_DEFAULT));
        }
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;

        String title = intent.getStringExtra("title");
        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Đến giờ thực hiện thói quen")
                .setContentText(title == null ? "Mở Habit Tracker để check-in" : title)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);
        NotificationManagerCompat.from(context).notify(intent.getIntExtra("id", title == null ? 1 : title.hashCode()), notification.build());
    }
}
