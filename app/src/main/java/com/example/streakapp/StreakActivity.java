package com.example.streakapp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class StreakActivity extends AppCompatActivity {

    private static final String PREFS = "streak_prefs";
    private static final String KEY_STREAK = "streak";
    private static final int START_STREAK = 11; // chuỗi ban đầu; tích lần đầu sẽ thành Day 12

    // 7 ô ngày T2..CN
    private final int[] dayIds = {R.id.imgDay1, R.id.imgDay2, R.id.imgDay3, R.id.imgDay4,
            R.id.imgDay5, R.id.imgDay6, R.id.imgDay7};

    private SharedPreferences prefs;
    private TextView tvDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_streak);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        tvDay = findViewById(R.id.tvDay);

        // Chừa chỗ cho thanh trạng thái / thanh điều hướng
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootStreak), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Thanh navbar dưới (dùng NavHelper của nhóm)
        NavHelper.bind(this, R.id.navHabit, MainHabitActivity.class, true);
        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, true);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);
        findViewById(R.id.btnBell).setOnClickListener(v ->
                Toast.makeText(this, "Thông báo", Toast.LENGTH_SHORT).show());

        // Chạm vào từng ô ngày để giữ chuỗi
        for (int i = 0; i < dayIds.length; i++) {
            final int index = i;
            View tile = (View) findViewById(dayIds[i]).getParent();
            tile.setOnClickListener(v -> onDayClicked(index));
        }

        // Nhấn giữ chữ "Day" để xóa hết dữ liệu, dùng khi thử nghiệm
        tvDay.setOnLongClickListener(v -> {
            prefs.edit().clear().apply();
            refreshUi();
            Toast.makeText(this, "Đã đặt lại chuỗi", Toast.LENGTH_SHORT).show();
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Quay lại từ màn chúc mừng (hoặc mở lại app): nếu đã đủ 7 ngày thì sang tuần mới
        if (isWeekComplete()) {
            startNewWeek();
        }
        refreshUi();
    }

    /** Chạm vào ô ngày. */
    private void onDayClicked(int index) {
        if (isChecked(index)) {
            return; // đã tích vàng rồi: giữ nguyên, không làm gì
        }
        int newStreak = prefs.getInt(KEY_STREAK, START_STREAK) + 1;
        prefs.edit()
                .putBoolean(dayKey(index), true)
                .putInt(KEY_STREAK, newStreak)
                .apply();

        // Hiện ngay dấu vàng và số Day mới
        setDayChecked(index, true);
        tvDay.setText(getString(R.string.day_format, newStreak));

        // Mở màn chúc mừng. Nếu đây là ô thứ 7, khi quay về onResume() sẽ tự reset sang tuần mới.
        Intent intent = new Intent(this, CongratulationActivity.class);
        intent.putExtra(CongratulationActivity.EXTRA_DAY, newStreak);
        startActivity(intent);
    }

    /** Sang tuần mới: đưa cả 7 dấu tích về trắng (bắt đầu lại từ T2). Số Day giữ nguyên. */
    private void startNewWeek() {
        SharedPreferences.Editor editor = prefs.edit();
        for (int i = 0; i < dayIds.length; i++) {
            editor.putBoolean(dayKey(i), false);
        }
        editor.apply();
    }

    /** Đủ 7 ô vàng chưa? */
    private boolean isWeekComplete() {
        for (int i = 0; i < dayIds.length; i++) {
            if (!isChecked(i)) {
                return false;
            }
        }
        return true;
    }

    /** Vẽ lại 7 dấu tích và số ngày theo dữ liệu đã lưu. */
    private void refreshUi() {
        for (int i = 0; i < dayIds.length; i++) {
            setDayChecked(i, isChecked(i));
        }
        tvDay.setText(getString(R.string.day_format, prefs.getInt(KEY_STREAK, START_STREAK)));
    }

    private boolean isChecked(int index) {
        return prefs.getBoolean(dayKey(index), false);
    }

    private String dayKey(int index) {
        return "day_" + index;
    }

    /**
     * @param index   0 = T2 ... 6 = CN
     * @param checked true = đã tích (dấu vàng check_mark_2), false = chưa tích (dấu trắng check_mark)
     */
    private void setDayChecked(int index, boolean checked) {
        ImageView img = findViewById(dayIds[index]);
        img.setImageResource(checked ? R.drawable.check_mark_2 : R.drawable.check_mark);
    }
}