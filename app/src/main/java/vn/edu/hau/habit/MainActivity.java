package vn.edu.hau.habit;

import android.os.Bundle;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private static final int RING_TARGET_DAYS = 20;
    private static final String[] HOME_HABITS = {"water", "book", "sleep"};

    private DatabaseHelper dbHelper;
    private String currentUserId;

    private LinearLayout layoutWeeklyDays;
    private TextView tvJournalContent;
    private TextView tvHabitSub;
    private CircularProgressIndicator progressStreak;
    private TextView tvTopBanner;
    private TextView tvStreakNumber;
    private ViewGroup rowMiniDays;
    private StreakStore streakStore;

    private final List<DayData> weekDays = new ArrayList<>();
    private int selectedIndex = 0;
    private String selectedDbDate = ""; // Định dạng yyyy-MM-dd để truy vấn DB

    private final SimpleDateFormat dbDateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private final SimpleDateFormat displayDateFormat = new SimpleDateFormat("d/M", Locale.getDefault());

    private TextView tvStreakPercent;
    static class DayData {
        String dayName;      // T2, T3...
        String dateText;     // 2/1
        String dbDate;       // 2027-01-02
        int doneCount;
        int totalCount;
        boolean isCompleted;
        boolean isFuture;
        String journalNote;
        String habitSummary;
        String moodCode;

        DayData(String dayName, String dateText, String dbDate,
                int doneCount, int totalCount, boolean isFuture,
                String habitSummary, String journalNote, String moodCode) {
            this.dayName = dayName;
            this.dateText = dateText;
            this.dbDate = dbDate;
            this.doneCount = doneCount;
            this.totalCount = totalCount;
            this.isCompleted = (totalCount > 0 && doneCount >= totalCount);
            this.isFuture = isFuture;
            this.habitSummary = habitSummary;
            this.journalNote = journalNote;
            this.moodCode = moodCode;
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
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, false);
        NavHelper.bind(this, R.id.layoutProgress, StreakActivity.class, false);
        NavHelper.bind(this, R.id.cardStreakJournal, StreakActivity.class, false);

        layoutWeeklyDays = findViewById(R.id.layoutWeeklyDays);
        tvJournalContent = findViewById(R.id.tvJournalContent);
        tvHabitSub = findViewById(R.id.tvHabitSub);
        progressStreak = findViewById(R.id.progressStreak);
        tvStreakPercent =findViewById(R.id.tvStreakPercent);
        tvTopBanner = findViewById(R.id.tvTopBanner);
        tvStreakNumber = findViewById(R.id.tvStreakNumber);
        rowMiniDays = findViewById(R.id.rowMiniDays);
        streakStore = StreakStore.get(this);

        // Chỉ đọc dữ liệu của tài khoản đang đăng nhập; không tự tạo user hoặc dữ liệu mẫu.
        dbHelper = new DatabaseHelper(this);
        currentUserId = getSharedPreferences("auth_session", MODE_PRIVATE).getString("user_id", null);
        if (currentUserId == null) {
            Intent login = new Intent(this, DangnhapActivity.class);
            login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(login);
            finish();
            return;
        }

        // 2. Lấy dữ liệu 7 ngày từ SQLite & hiển thị
        initWeekData();
        renderWeeklyCalendar();
        updateDashboardByDay(selectedIndex);
    }

    // Tự động làm mới dữ liệu khi quay lại từ MainHabitActivity / StatisticsActivity
    @Override
    protected void onResume() {
        super.onResume();
        if (dbHelper != null && currentUserId != null) {
            DailyCheckIn.onAppOpen(this);
            initWeekData();
            renderWeeklyCalendar();
            updateDashboardByDay(selectedIndex);
            bindStreakSummary();
        }
    }

    private void initWeekData() {
        weekDays.clear();
        String[] dayNames = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

        Calendar today = Calendar.getInstance();
        int todayDayOfWeek = today.get(Calendar.DAY_OF_WEEK);
        int todayIndex = (todayDayOfWeek == Calendar.SUNDAY) ? 6 : todayDayOfWeek - 2;

        boolean selectedDateFound = false;

        Calendar cal = (Calendar) today.clone();
        cal.add(Calendar.DAY_OF_MONTH, -todayIndex); // Lùi về Thứ 2 đầu tuần

        for (int i = 0; i < 7; i++) {
            String dbDate = dbDateFormat.format(cal.getTime());
            String dateStr = displayDateFormat.format(cal.getTime());
            boolean isFuture = i > todayIndex;

            int[] progress = isFuture ? new int[]{0, 0} : dbHelper.getHabitProgressForDate(currentUserId, dbDate);
            int doneCount = progress[0];
            int totalHabits = progress[1];

            String habitText = isFuture
                    ? "Chưa tới ngày"
                    : "Hoàn thành: " + doneCount + "/" + totalHabits + " thói quen";

            // Lấy nhật ký từ bảng JOURNAL_ENTRY
            String[] journal = dbHelper.getJournalByDate(currentUserId, dbDate);
            String moodCode = isFuture ? null : dbHelper.getMoodCodeByDate(currentUserId, dbDate);
            String note;
            if (journal != null && journal[1] != null && !journal[1].trim().isEmpty()) {
                note = journal[1];
            } else {
                note = isFuture
                        ? "• Chưa có ghi chép cho ngày này."
                        : "• Chưa viết nhật ký ngày " + dateStr + ".";
            }

            weekDays.add(new DayData(dayNames[i], dateStr, dbDate, doneCount, totalHabits, isFuture, habitText, note, moodCode));

            if (dbDate.equals(selectedDbDate)) {
                selectedIndex = i;
                selectedDateFound = true;
            }
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        if (!selectedDateFound) selectedIndex = todayIndex;
    }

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
            dayCol.setGravity(Gravity.CENTER);
            dayCol.setPadding(dpToPx(2), dpToPx(8), dpToPx(2), dpToPx(6));

            LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(
                    0, dpToPx(88), 1f);
            colParams.setMargins(dpToPx(2), 0, dpToPx(2), 0);
            dayCol.setLayoutParams(colParams);

            dayCol.setBackgroundResource(isSelected ? R.drawable.bg_day_active : R.drawable.bg_day_normal);
            dayCol.setAlpha(data.isFuture ? 0.5f : 1.0f);

            TextView tvDay = new TextView(this);
            tvDay.setText(data.dayName);
            tvDay.setTextSize(10.5f);
            tvDay.setGravity(Gravity.CENTER);
            tvDay.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            tvDay.setTextColor(isSelected ? colorWhite : colorSecondary);

            TextView tvDate = new TextView(this);
            tvDate.setText(data.dateText);
            tvDate.setTextSize(10f);
            tvDate.setGravity(Gravity.CENTER);
            tvDate.getPaint().setFakeBoldText(true);
            tvDate.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            tvDate.setTextColor(isSelected ? colorWhite : colorPrimary);

            FrameLayout circleWrapper = new FrameLayout(this);
            LinearLayout.LayoutParams circleParams = new LinearLayout.LayoutParams(dpToPx(30), dpToPx(30));
            circleParams.topMargin = dpToPx(6);
            circleWrapper.setLayoutParams(circleParams);
            circleWrapper.setBackgroundResource(R.drawable.bg_circle_mood);

            if (!data.isFuture) {
                ImageView ivMood = new ImageView(this);
                ivMood.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                ivMood.setPadding(dpToPx(2), dpToPx(2), dpToPx(2), dpToPx(2));
                ivMood.setImageResource(moodIconFor(data));
                ivMood.setContentDescription(moodDescriptionFor(data));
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

            dayCol.setOnClickListener(v -> {
                if (data.isFuture) {
                    Toast.makeText(this, "Chưa đến ngày này!", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (selectedIndex != index) {
                    selectedIndex = index;
                    renderWeeklyCalendar();
                    updateDashboardByDay(index);
                    bindStreakSummary();
                }
            });

            layoutWeeklyDays.addView(dayCol);
        }
    }

    private int dpToPx(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private int moodIconFor(DayData data) {
        if ("very_sad".equals(data.moodCode)) return R.drawable.ic_mood_very_sad;
        if ("sad".equals(data.moodCode)) return R.drawable.ic_mood_sad;
        if ("normal".equals(data.moodCode)) return R.drawable.ic_mood_normal;
        if ("happy".equals(data.moodCode)) return R.drawable.ic_mood_happy;
        if ("great".equals(data.moodCode)) return R.drawable.ic_mood_great;
        int percent = data.totalCount == 0 ? 0 : data.doneCount * 100 / data.totalCount;
        if (percent < 25) return R.drawable.ic_mood_sad;
        if (percent < 50) return R.drawable.ic_mood_normal;
        if (percent < 75) return R.drawable.ic_mood_happy;
        return R.drawable.ic_mood_great;
    }

    private String moodDescriptionFor(DayData data) {
        if (data.moodCode != null) return "Tâm trạng đã ghi ngày " + data.dateText;
        int percent = data.totalCount == 0 ? 0 : data.doneCount * 100 / data.totalCount;
        return "Hoàn thành " + percent + "% thói quen ngày " + data.dateText;
    }

    private static TextView textAt(ViewGroup parent, int index) {
        if (parent != null && index < parent.getChildCount() && parent.getChildAt(index) instanceof TextView) {
            return (TextView) parent.getChildAt(index);
        }
        return null;
    }

    private void bindStreakSummary() {
        long today = StreakStore.today();
        Set<Long> days = streakStore.getDays();
        int current = StreakStore.currentStreak(days, today);
        int percent = Math.min(100, current * 100 / RING_TARGET_DAYS);
        if (tvTopBanner != null) {
            tvTopBanner.setText(current > 0
                    ? "✨ Chuỗi " + current + " ngày • Bạn đang làm rất tốt! ✨"
                    : "✨ Mở app mỗi ngày để bắt đầu chuỗi của bạn! ✨");
        }
        if (tvStreakNumber != null) tvStreakNumber.setText(String.valueOf(current));
        if (tvStreakPercent != null) tvStreakPercent.setText("CHUỖI\n" + percent + "%");
        if (progressStreak != null) progressStreak.setProgress(percent);

        if (rowMiniDays == null) return;
        int green = 0xFF8BB954;
        int orange = ContextCompat.getColor(this, R.color.orange_accent);
        for (int i = 0; i < 4 && i < rowMiniDays.getChildCount(); i++) {
            View child = rowMiniDays.getChildAt(i);
            if (!(child instanceof ViewGroup)) continue;
            ViewGroup col = (ViewGroup) child;
            long day = today - 3 + i;
            TextView label = textAt(col, 0);
            if (label != null) label.setText(i == 3 ? "Hôm nay" : StreakStore.weekdayLabel(day));
            if (col.getChildCount() > 1 && col.getChildAt(1) instanceof CircularProgressIndicator) {
                CircularProgressIndicator circle = (CircularProgressIndicator) col.getChildAt(1);
                int done = (days.contains(day) ? 1 : 0) + habitsDone(day);
                circle.setIndicatorColor(i == 3 ? orange : green);
                circle.setTrackColor(0xFF4E7030);
                circle.setProgress(done * 100 / 4);
            }
        }
    }

    private int habitsDone(long day) {
        int count = 0;
        for (String key : HOME_HABITS) if (streakStore.getHabitDays(key).contains(day)) count++;
        return count;
    }

    private void updateDashboardByDay(int index) {
        DayData data = weekDays.get(index);
        selectedDbDate = data.dbDate;

        // 1. Cập nhật tóm tắt thói quen
        if (tvHabitSub != null) {
            tvHabitSub.setText(data.habitSummary);
        }

        // Cập nhật nội dung Nhật ký theo ngày đang chọn.
        if (tvJournalContent != null) {
            String[] journal = dbHelper.getJournalByDate(currentUserId, data.dbDate);
            if (journal != null && journal[1] != null && !journal[1].trim().isEmpty()) {
                tvJournalContent.setText(journal[1]);
            } else {
                tvJournalContent.setText(data.isFuture
                        ? "• Chưa có ghi chép cho ngày này."
                        : "• Chưa viết nhật ký ngày " + data.dateText + ".");
            }
        }
    }
}
