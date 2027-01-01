package vn.edu.hau.habit;

import android.app.Activity;
import android.content.Intent;

public final class DailyCheckIn {

    private DailyCheckIn() {
    }

    public static void onAppOpen(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        StreakStore store = StreakStore.get(activity);
        if (!store.hasUser()) {
            return;
        }
        long today = StreakStore.today();
        if (!store.checkInToday(today)) {
            return; // hôm nay đã check-in rồi
        }
        int streak = Math.max(1, StreakStore.currentStreak(store.getDays(), today));
        Intent intent = new Intent(activity, CongratulationActivity.class);
        intent.putExtra(CongratulationActivity.EXTRA_DAY, streak);
        activity.startActivity(intent);
    }
}