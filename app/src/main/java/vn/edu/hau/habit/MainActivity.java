package vn.edu.hau.habit;

import android.os.Bundle;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.progressindicator.CircularProgressIndicator;

/**
 * Màn chính. Phần Chuỗi hiển thị số liệu THẬT từ StreakStore (cùng dữ liệu với màn Streak):
 *  - Banner trên cùng, vòng tròn "N ngày / CHUỖI x%", lịch tuần (✓ = ngày đã check-in),
 *  - thẻ "Chuỗi và nhật ký" (4 ngày gần nhất), "Thói quen: k/3" và nội dung nhật ký theo ngày đang chọn.
 * Mỗi lần vào màn chính: nếu hôm nay chưa check-in thì DailyCheckIn tự check-in và mở màn chúc mừng;
 * quay lại từ màn chúc mừng thì màn chính cập nhật ngay chuỗi mới.
 */
public class MainActivity extends AppCompatActivity {
    /** Vòng tròn chuỗi tính % theo thử thách kỉ lục 20 ngày (giống thanh đầu tiên ở màn Streak). */
    private static final int RING_TARGET_DAYS = 20;
    /** 3 thói quen hiển thị ở thẻ "Thói quen" của màn chính. */
    private static final String[] HOME_HABITS = {"water", "book", "sleep"};
    private static final String[] HOME_HABIT_NAMES = {"Uống nước", "Đọc sách", "Đi ngủ"};

    private LinearLayout layoutWeeklyDays;
    private TextView tvJournalContent;
    private TextView tvHabitSub;
    private TextView tvTopBanner;
    private TextView tvStreakNumber;
    private TextView tvStreakPercent;
    private CircularProgressIndicator progressStreak;
    private ViewGroup rowMiniDays; // hàng 4 vòng tròn trong thẻ "Chuỗi và nhật ký"

    private StreakStore store;

    private List<DayData> weekDays = new ArrayList<>();
    private int selectedIndex = 3;
    private String selectedDateString = "";

    // Model lưu dữ liệu cho mỗi ngày
    static class DayData {
        String dayName;      // T2, T3...
        String dateText;     // 22/12
        boolean isCompleted; // Đã check-in chưa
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

        store = StreakStore.get(this);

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

        // Các view của phần Chuỗi (tìm theo id có sẵn, rồi theo vị trí con để không phải sửa XML)
        tvTopBanner = findViewById(R.id.tvTopBanner);
        progressStreak = findViewById(R.id.progressStreak);
        View ring = findViewById(R.id.layoutProgress);
        if (ring instanceof ViewGroup && ((ViewGroup) ring).getChildCount() > 1
                && ((ViewGroup) ring).getChildAt(1) instanceof ViewGroup) {
            ViewGroup texts = (ViewGroup) ((ViewGroup) ring).getChildAt(1); // [365] [ngày] [CHUỖI 14%]
            tvStreakNumber = textAt(texts, 0);
            tvStreakPercent = textAt(texts, 2);
        }
        View card = findViewById(R.id.cardStreakJournal);
        if (card instanceof ViewGroup && ((ViewGroup) card).getChildCount() > 2
                && ((ViewGroup) card).getChildAt(2) instanceof ViewGroup) {
            rowMiniDays = (ViewGroup) ((ViewGroup) card).getChildAt(2); // hàng Ngày 1..4
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Hôm nay chưa check-in: tự check-in và mở màn chúc mừng. Đã check-in rồi: không làm gì.
        DailyCheckIn.onAppOpen(this);
        // Vẽ lại toàn bộ số liệu chuỗi (cũng chạy khi quay về từ màn chúc mừng)
        refreshHome();
    }

    private void refreshHome() {
        initWeekData();
        renderWeeklyCalendar();
        updateDashboardByDay(selectedIndex);
        bindStreakSummary();
    }

    private static TextView textAt(ViewGroup parent, int index) {
        if (index < parent.getChildCount() && parent.getChildAt(index) instanceof TextView) {
            return (TextView) parent.getChildAt(index);
        }
        return null;
    }

    // ------------------------------------------------------------------ số liệu chuỗi thật

    /** Số thói quen (trong 3 thói quen của màn chính) đã hoàn thành trong một ngày. */
    private int habitsDone(long day) {
        int n = 0;
        for (String k : HOME_HABITS) {
            if (store.getHabitDays(k).contains(day)) {
                n++;
            }
        }
        return n;
    }

    /** Banner, vòng tròn chuỗi và thẻ "Chuỗi và nhật ký" từ dữ liệu thật. */
    private void bindStreakSummary() {
        long today = StreakStore.today();
        Set<Long> days = store.getDays();
        int current = StreakStore.currentStreak(days, today);
        int percent = Math.min(100, current * 100 / RING_TARGET_DAYS);

        if (tvTopBanner != null) {
            tvTopBanner.setText(current > 0
                    ? "✨ Chuỗi " + current + " ngày • Bạn đang làm rất tốt! ✨"
                    : "✨ Mở app mỗi ngày để bắt đầu chuỗi của bạn! ✨");
        }
        if (tvStreakNumber != null) {
            tvStreakNumber.setText(String.valueOf(current));
        }
        if (tvStreakPercent != null) {
            tvStreakPercent.setText("CHUỖI\n" + percent + "%");
        }
        if (progressStreak != null) {
            progressStreak.setProgress(percent);
        }

        // 4 ngày gần nhất (cũ -> hôm nay): vòng đầy dần theo số việc đã làm (check-in + 3 thói quen)
        if (rowMiniDays != null) {
            int green = 0xFF8BB954;
            int orange = ContextCompat.getColor(this, R.color.orange_accent);
            for (int i = 0; i < 4 && i < rowMiniDays.getChildCount(); i++) {
                if (!(rowMiniDays.getChildAt(i) instanceof ViewGroup)) {
                    continue;
                }
                ViewGroup col = (ViewGroup) rowMiniDays.getChildAt(i);
                long day = today - 3 + i;
                TextView label = textAt(col, 0);
                if (label != null) {
                    label.setText(i == 3 ? "Hôm nay" : StreakStore.weekdayLabel(day));
                }
                if (col.getChildCount() > 1 && col.getChildAt(1) instanceof CircularProgressIndicator) {
                    CircularProgressIndicator c = (CircularProgressIndicator) col.getChildAt(1);
                    int done = (days.contains(day) ? 1 : 0) + habitsDone(day);
                    c.setIndicatorColor(i == 3 ? orange : green);
                    c.setTrackColor(0xFF4E7030);
                    c.setProgress(done * 100 / 4);
                }
            }
        }
    }

    // Lấy 7 ngày của tuần hiện tại theo ngày thật của máy; ✓ = ngày đã check-in
    private void initWeekData() {
        weekDays.clear();
        String[] dayNames = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

        long today = StreakStore.today();
        long monday = StreakStore.mondayOf(today);
        selectedIndex = (int) (today - monday);
        Set<Long> checkedDays = store.getDays();

        for (int i = 0; i < 7; i++) {
            long day = monday + i;
            String full = StreakStore.format(day);              // d/m/yyyy
            String dateStr = full.substring(0, full.lastIndexOf('/')); // d/m
            boolean isFuture = day > today;
            boolean isCompleted = checkedDays.contains(day);

            int done = isFuture ? 0 : habitsDone(day);
            String habitText;
            if (isFuture) {
                habitText = "Chưa tới ngày";
            } else if (day == today) {
                habitText = "Hôm nay: " + done + "/" + HOME_HABITS.length + " thói quen";
            } else {
                habitText = "Hoàn thành " + done + "/" + HOME_HABITS.length + " thói quen";
            }

            String note;
            if (isFuture) {
                note = "• Chưa có ghi chép cho ngày này.";
            } else {
                StringBuilder sb = new StringBuilder();
                sb.append(isCompleted ? "• Đã check-in ✓" : "• Chưa check-in");
                for (int h = 0; h < HOME_HABITS.length; h++) {
                    boolean ok = store.getHabitDays(HOME_HABITS[h]).contains(day);
                    sb.append("\n• ").append(HOME_HABIT_NAMES[h]).append(ok ? ": đã đạt ✓" : ": chưa đạt");
                }
                note = sb.toString();
            }

            weekDays.add(new DayData(dayNames[i], dateStr, isCompleted, isFuture, habitText, note));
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