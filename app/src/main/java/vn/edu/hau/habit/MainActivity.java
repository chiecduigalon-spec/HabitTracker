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
    private int selectedIndex = 3; // Giáº£ sá»­ index 3 lÃ  ngÃ y hÃ´m nay (T5)
    private String selectedDateString = "";

    // Model lÆ°u dá»¯ liá»‡u cho má»—i ngÃ y
    static class DayData {
        String dayName;      // T2, T3...
        String dateText;     // 22/12
        boolean isCompleted; // ÄÃ£ hoÃ n thÃ nh chÆ°a
        boolean isFuture;    // NgÃ y tÆ°Æ¡ng lai (chÆ°a tá»›i)
        String journalNote;  // Ná»™i dung nháº­t kÃ½ ngÃ y Ä‘Ã³
        String habitSummary; // TÃ³m táº¯t thÃ³i quen ngÃ y Ä‘Ã³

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
        // ThÃªm id android:id="@+id/tvJournalContent" vÃ o TextView ná»™i dung trong card Nháº­t KÃ½ cá»§a báº¡n
        tvJournalContent = findViewById(R.id.tvJournalContent);
        tvHabitSub = findViewById(R.id.tvHabitSub);

        initWeekData();
        renderWeeklyCalendar();
        updateDashboardByDay(selectedIndex);
//        setupNavigation();
    }

    // Tá»± Ä‘á»™ng láº¥y 7 ngÃ y cá»§a tuáº§n hiá»‡n táº¡i dá»±a trÃªn ngÃ y tháº­t cá»§a mÃ¡y
    private void initWeekData() {
        weekDays.clear();
        String[] dayNames = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

        Calendar today = Calendar.getInstance();
        int todayDayOfWeek = today.get(Calendar.DAY_OF_WEEK);
        // Chuyá»ƒn Ä‘á»•i: Chá»§ nháº­t (1) -> index 6, Thá»© 2 (2) -> index 0
        int todayIndex = (todayDayOfWeek == Calendar.SUNDAY) ? 6 : todayDayOfWeek - 2;
        selectedIndex = todayIndex;

        Calendar cal = (Calendar) today.clone();
        cal.add(Calendar.DAY_OF_MONTH, -todayIndex); // LÃ¹i vá» Thá»© 2 Ä‘áº§u tuáº§n

        for (int i = 0; i < 7; i++) {
            int day = cal.get(Calendar.DAY_OF_MONTH);
            int month = cal.get(Calendar.MONTH) + 1;
            String dateStr = day + "/" + month;
            boolean isFuture = i > todayIndex;
            boolean isCompleted = i < todayIndex; // Giáº£ láº­p cÃ¡c ngÃ y trÆ°á»›c Ä‘Ã£ hoÃ n thÃ nh

            String habitText = isFuture ? "ChÆ°a tá»›i ngÃ y" : (i == todayIndex ? "HÃ´m nay: 2/3 thÃ³i quen" : "HoÃ n thÃ nh 3/3 thÃ³i quen");
            String note = isFuture
                    ? "â€¢ ChÆ°a cÃ³ ghi chÃ©p cho ngÃ y nÃ y."
                    : (i == todayIndex
                    ? "â€¢ Má»™t ngÃ y bÃ¬nh yÃªn ðŸŒ¿\nâ€¢ Äá»c 15 trang & uá»‘ng 2L nÆ°á»›c\nâ€¢ Äang thá»±c hiá»‡n thÃ³i quen! âœ¨"
                    : "â€¢ Nháº­t kÃ½ ngÃ y " + dateStr + "\nâ€¢ ÄÃ£ uá»‘ng Ä‘á»§ 2L nÆ°á»›c\nâ€¢ Ngá»§ sá»›m trÆ°á»›c 23h ðŸŒ™");

            weekDays.add(new DayData(dayNames[i], dateStr, isCompleted, isFuture, habitText, note));
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    // Váº½ láº¡i 7 cá»™t lá»‹ch tuáº§n má»—i khi ngÆ°á»i dÃ¹ng báº¥m chá»n ngÃ y má»›i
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
            dayCol.setGravity(Gravity.CENTER); // CÄƒn giá»¯a cáº£ ngang láº«n dá»c bÃªn trong Ã´
            dayCol.setPadding(dpToPx(2), dpToPx(8), dpToPx(2), dpToPx(6));

            LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(
                    0, dpToPx(88), 1f);
            colParams.setMargins(dpToPx(2), 0, dpToPx(2), 0);
            dayCol.setLayoutParams(colParams);

            // Äá»•i ná»n khi ngÃ y Ä‘Æ°á»£c chá»n
            dayCol.setBackgroundResource(isSelected ? R.drawable.bg_day_active : R.drawable.bg_day_normal);
            if (data.isFuture) {
                dayCol.setAlpha(0.5f); // LÃ m má» ngÃ y chÆ°a tá»›i
            }

            // Thá»© (T2, T3...)
            TextView tvDay = new TextView(this);
            tvDay.setText(data.dayName);
            tvDay.setTextSize(10.5f);
            tvDay.setGravity(Gravity.CENTER);
            tvDay.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            tvDay.setTextColor(isSelected ? colorWhite : colorSecondary);

            // NgÃ y (21/12)
            TextView tvDate = new TextView(this);
            tvDate.setText(data.dateText);
            tvDate.setTextSize(10f); // Giáº£m nháº¹ Ä‘á»ƒ khÃ´ng trÃ n viá»n
            tvDate.setGravity(Gravity.CENTER);
            tvDate.getPaint().setFakeBoldText(true);
            tvDate.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            tvDate.setTextColor(isSelected ? colorWhite : colorPrimary);

            // VÃ²ng trÃ²n mood / dáº¥u tick (30dp x 30dp)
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
                tvCheck.setText(data.isCompleted ? "âœ“" : "");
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

            // Báº¯t sá»± kiá»‡n click chuyá»ƒn ngÃ y
            dayCol.setOnClickListener(v -> {
                if (data.isFuture) {
                    Toast.makeText(this, "ChÆ°a Ä‘áº¿n ngÃ y nÃ y!", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (selectedIndex != index) {
                    selectedIndex = index;
                    renderWeeklyCalendar();      // Cáº­p nháº­t láº¡i mÃ u ná»n 7 Ã´ lá»‹ch
                    updateDashboardByDay(index); // Cáº­p nháº­t ná»™i dung Nháº­t kÃ½ / ThÃ³i quen
                }
            });

            layoutWeeklyDays.addView(dayCol);
        }
    }

    // Cáº­p nháº­t ná»™i dung trÃªn giao diá»‡n theo ngÃ y Ä‘ang chá»n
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