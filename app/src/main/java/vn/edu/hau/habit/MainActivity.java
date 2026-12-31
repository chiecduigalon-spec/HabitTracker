package vn.edu.hau.habit;

import android.os.Bundle;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {
    private LinearLayout layoutWeeklyDays;
    private TextView tvJournalContent;
    private TextView tvHabitSub;

    private List<DayData> weekDays = new ArrayList<>();
    private int selectedIndex = 3; // Giả sử index 3 là ngày hôm nay (T5)
    private String selectedDateString = "";

    // Model lưu dữ liệu cho mỗi ngày
    static class DayData {
        String dayName;      // T2, T3...
        String dateText;     // 22/12
        boolean isCompleted; // Đã hoàn thành chưa
        boolean isFuture;    // Ngày tương lai (chưa tới)
        String journalNote;  // Nội dung nhật ký ngày đó
        String habitSummary; // Tóm tắt thói quen ngày đó

        DayData(String dayName, String dateText, boolean isCompleted, boolean isFuture, String habitSummary, String journalNote) {
            this.dayName = dayName;
            this.dateText = dateText;
            this.isCompleted = isCompleted;
            this.isFuture = isFuture;
            this.habitSummary = habitSummary;
            this.journalNote = journalNote;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, true);
        NavHelper.bind(this, R.id.navHabit, MainHabitActivity.class, true);
        NavHelper.bind(this, R.id.navAi, MainAiActivity.class, true);
        NavHelper.bind(this, R.id.navProfile, AccountActivity.class, false);
        NavHelper.bind(this, R.id.layoutProgress, StreakActivity.class, false);
        NavHelper.bind(this, R.id.cardStreakJournal, StreakActivity.class, false);
        layoutWeeklyDays = findViewById(R.id.layoutWeeklyDays);
        // Thêm id android:id="@+id/tvJournalContent" vào TextView nội dung trong card Nhật Ký của bạn
        tvJournalContent = findViewById(R.id.tvJournalContent);
        tvHabitSub = findViewById(R.id.tvHabitSub);

        initWeekData();
        renderWeeklyCalendar();
        updateDashboardByDay(selectedIndex);
//        setupNavigation();
    }

    // Mỗi lần mở app / quay lại màn chính: tự check-in ngày hôm nay (nếu đã đăng nhập)
    // và hiện hộp thoại "Điểm danh hôm nay!" đúng 1 lần mỗi ngày.
    @Override
    protected void onResume() {
        super.onResume();
        DailyCheckIn.onAppOpen(this);
    }

    // Tự động lấy 7 ngày của tuần hiện tại dựa trên ngày thật của máy
    private void initWeekData() {
        weekDays.clear();
        String[] dayNames = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

        Calendar today = Calendar.getInstance();
        int todayDayOfWeek = today.get(Calendar.DAY_OF_WEEK);
        // Chuyển đổi: Chủ nhật (1) -> index 6, Thứ 2 (2) -> index 0
        int todayIndex = (todayDayOfWeek == Calendar.SUNDAY) ? 6 : todayDayOfWeek - 2;
        selectedIndex = todayIndex;

        Calendar cal = (Calendar) today.clone();
        cal.add(Calendar.DAY_OF_MONTH, -todayIndex); // Lùi về Thứ 2 đầu tuần

        for (int i = 0; i < 7; i++) {
            int day = cal.get(Calendar.DAY_OF_MONTH);
            int month = cal.get(Calendar.MONTH) + 1;
            String dateStr = day + "/" + month;
            boolean isFuture = i > todayIndex;
            boolean isCompleted = i < todayIndex; // Giả lập các ngày trước đã hoàn thành

            String habitText = isFuture ? "Chưa tới ngày" : (i == todayIndex ? "Hôm nay: 2/3 thói quen" : "Hoàn thành 3/3 thói quen");
            String note = isFuture
                    ? "• Chưa có ghi chép cho ngày này."
                    : (i == todayIndex
                    ? "• Một ngày bình yên 🌿\n• Đọc 15 trang & uống 2L nước\n• Đang thực hiện thói quen! ✨"
                    : "• Nhật ký ngày " + dateStr + "\n• Đã uống đủ 2L nước\n• Ngủ sớm trước 23h 🌙");

            weekDays.add(new DayData(dayNames[i], dateStr, isCompleted, isFuture, habitText, note));
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    // Vẽ lại 7 cột lịch tuần mỗi khi người dùng bấm chọn ngày mới
    private void renderWeeklyCalendar() {
        layoutWeeklyDays.removeAllViews();

        int colorWhite = ContextCompat.getColor(this, R.color.panel_white);
        int colorPrimary = ContextCompat.getColor(this, R.color.text_dark);
        int colorSecondary = ContextCompat.getColor(this, R.color.text_muted);
        int colorMediumGreen = ContextCompat.getColor(this, R.color.medium_green);

        for (int i = 0; i < weekDays.size(); i++) {
            final int index = i;
            DayData data = weekDays.get(i);
            boolean isSelected = (i == selectedIndex);

            LinearLayout dayCol = new LinearLayout(this);
            dayCol.setOrientation(LinearLayout.VERTICAL);
            dayCol.setGravity(Gravity.CENTER); // Căn giữa cả ngang lẫn dọc bên trong ô
            dayCol.setPadding(dpToPx(2), dpToPx(8), dpToPx(2), dpToPx(6));

            LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(
                    0, dpToPx(88), 1f);
            colParams.setMargins(dpToPx(2), 0, dpToPx(2), 0);
            dayCol.setLayoutParams(colParams);

            // Đổi nền khi ngày được chọn
            dayCol.setBackgroundResource(isSelected ? R.drawable.bg_day_active : R.drawable.bg_day_normal);
            if (data.isFuture) {
                dayCol.setAlpha(0.5f); // Làm mờ ngày chưa tới
            }

            // Thứ (T2, T3...)
            TextView tvDay = new TextView(this);
            tvDay.setText(data.dayName);
            tvDay.setTextSize(10.5f);
            tvDay.setGravity(Gravity.CENTER);
            tvDay.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            tvDay.setTextColor(isSelected ? colorWhite : colorSecondary);

            // Ngày (21/12)
            TextView tvDate = new TextView(this);
            tvDate.setText(data.dateText);
            tvDate.setTextSize(10f); // Giảm nhẹ để không tràn viền
            tvDate.setGravity(Gravity.CENTER);
            tvDate.getPaint().setFakeBoldText(true);
            tvDate.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            tvDate.setTextColor(isSelected ? colorWhite : colorPrimary);

            // Vòng tròn mood / dấu tick (30dp x 30dp)
            FrameLayout circleWrapper = new FrameLayout(this);
            LinearLayout.LayoutParams circleParams = new LinearLayout.LayoutParams(dpToPx(30), dpToPx(30));
            circleParams.topMargin = dpToPx(6);
            circleWrapper.setLayoutParams(circleParams);
            circleWrapper.setBackgroundResource(R.drawable.bg_circle_mood);

            if (isSelected) {
                ImageView ivMood = new ImageView(this);
                ivMood.setImageResource(R.drawable.img_capy_mini);
                ivMood.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                ivMood.setPadding(dpToPx(2), dpToPx(2), dpToPx(2), dpToPx(2));
                circleWrapper.addView(ivMood, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            } else {
                TextView tvCheck = new TextView(this);
                tvCheck.setText(data.isCompleted ? "✓" : "");
                tvCheck.setTextSize(12f);
                tvCheck.getPaint().setFakeBoldText(true);
                tvCheck.setTextColor(colorMediumGreen);
                tvCheck.setGravity(Gravity.CENTER);
                circleWrapper.addView(tvCheck, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            }

            dayCol.addView(tvDay);
            dayCol.addView(tvDate);
            dayCol.addView(circleWrapper);

            // Bắt sự kiện click chuyển ngày
            dayCol.setOnClickListener(v -> {
                if (data.isFuture) {
                    Toast.makeText(this, "Chưa đến ngày này!", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (selectedIndex != index) {
                    selectedIndex = index;
                    renderWeeklyCalendar();      // Cập nhật lại màu nền 7 ô lịch
                    updateDashboardByDay(index); // Cập nhật nội dung Nhật ký / Thói quen
                }
            });

            layoutWeeklyDays.addView(dayCol);
        }
    }

    // Cập nhật nội dung trên giao diện theo ngày đang chọn
    private void updateDashboardByDay(int index) {
        DayData data = weekDays.get(index);
        selectedDateString = data.dateText;

        if (tvJournalContent != null) {
            tvJournalContent.setText(data.journalNote);
        }
        if (tvHabitSub != null) {
            tvHabitSub.setText(data.habitSummary);
        }
    }

    private int dpToPx(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

}