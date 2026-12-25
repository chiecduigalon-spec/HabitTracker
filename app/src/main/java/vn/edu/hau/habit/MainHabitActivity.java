package vn.edu.hau.habit;

import android.app.TimePickerDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class MainHabitActivity extends AppCompatActivity {

    private LinearLayout weekDaysRow;
    private TextView tvCalendarMonth, tvCurrentDate, tvTodayDate, btnPreviousMonth, btnNextMonth;

    // Habit Cards & Water Ring
    private View habitWater, btnDrinkIconAdd;
    private LinearLayout habitReading, habitWalking, habitSleep;
    private CircularProgressIndicator progressDrinkRing;
    private TextView tvWaterProgress, tvDrinkTarget, tvReadingProgress, tvWalkingProgress, tvSleepTime;
    private TextView btnWaterAction, btnReadingAction, btnWalkingAction, btnSleepAction;

    // Progress, Checklist & Mood
    private TextView tvCompletedSummary, tvProgressPercent, tvChecklistSubtitle, tvMoodStatus;
    private ProgressBar progressToday;
    private CheckBox checkWater, checkReading, checkWalking, checkSleep;

    private int waterMl = 2210;
    private final int waterGoalMl = 2000;
    private int readingMinutes = 20, readingGoal = 20;
    private CountDownTimer readingTimer;
    private long remainingMillis = 20 * 60 * 1000L;
    private boolean isTimerRunning = false;

    private int walkingSteps = 4200, walkingGoal = 6000;
    private String stepSource = "Health Connect";
    private int sleepHour = 22, sleepMinute = 30;

    private final Calendar todayCal = getStartOfDay(Calendar.getInstance());
    private Calendar selectedCal = (Calendar) todayCal.clone();
    private Calendar currentWeekStart = getMondayOfWeek(todayCal);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_habit);

        initViews();
        setupHabitCardMeshes();
        setupCalendarControls();
        setupHabitActions();
        setupMoodListeners();
        renderHabitWeek();
        renderHabitState();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (readingTimer != null) readingTimer.cancel();
    }

    private void initViews() {
        weekDaysRow = findViewById(R.id.weekDaysRow);
        tvCalendarMonth = findViewById(R.id.tvCalendarMonth);
        tvCurrentDate = findViewById(R.id.tvCurrentDate);
        tvTodayDate = findViewById(R.id.tvTodayDate);
        btnPreviousMonth = findViewById(R.id.btnPreviousMonth);
        btnNextMonth = findViewById(R.id.btnNextMonth);

        habitWater = findViewById(R.id.habitWater);
        habitReading = findViewById(R.id.habitReading);
        habitWalking = findViewById(R.id.habitWalking);
        habitSleep = findViewById(R.id.habitSleep);

        progressDrinkRing = findViewById(R.id.progressDrinkRing);
        btnDrinkIconAdd = findViewById(R.id.btnDrinkIconAdd);
        tvWaterProgress = findViewById(R.id.tvWaterProgress);
        tvDrinkTarget = findViewById(R.id.tvDrinkTarget);
        tvReadingProgress = findViewById(R.id.tvReadingProgress);
        tvWalkingProgress = findViewById(R.id.tvWalkingProgress);
        tvSleepTime = findViewById(R.id.tvSleepTime);

        btnWaterAction = findViewById(R.id.btnWaterAction);
        btnReadingAction = findViewById(R.id.btnReadingAction);
        btnWalkingAction = findViewById(R.id.btnWalkingAction);
        btnSleepAction = findViewById(R.id.btnSleepAction);

        tvCompletedSummary = findViewById(R.id.tvCompletedSummary);
        tvProgressPercent = findViewById(R.id.tvProgressPercent);
        progressToday = findViewById(R.id.progressToday);

        tvMoodStatus = findViewById(R.id.tvMoodStatus);
    }

    private void setupHabitCardMeshes() {
        float radiusPx = 18f * getResources().getDisplayMetrics().density;
        bindCardMesh(habitReading, CardMeshDrawable.forReading(radiusPx), radiusPx);
        bindCardMesh(habitWalking, CardMeshDrawable.forWalking(radiusPx), radiusPx);
        bindCardMesh(habitSleep, CardMeshDrawable.forSleep(radiusPx), radiusPx);
    }

    private void bindCardMesh(View card, CardMeshDrawable drawable, float radiusPx) {
        if (card == null) return;
        card.setBackground(drawable);
        CardMeshDrawable.applyOutline(card, radiusPx);
    }

    private void setupCalendarControls() {
        btnPreviousMonth.setOnClickListener(v -> {
            currentWeekStart.add(Calendar.DAY_OF_MONTH, -7);
            renderHabitWeek();
        });
        btnNextMonth.setOnClickListener(v -> {
            currentWeekStart.add(Calendar.DAY_OF_MONTH, 7);
            renderHabitWeek();
        });
    }

    private void renderHabitWeek() {
        Calendar midWeek = (Calendar) currentWeekStart.clone();
        midWeek.add(Calendar.DAY_OF_MONTH, 3);
        tvCalendarMonth.setText(String.format(Locale.getDefault(), "Tháng %d, %d",
                midWeek.get(Calendar.MONTH) + 1, midWeek.get(Calendar.YEAR)));
        tvCurrentDate.setText(String.format(Locale.getDefault(), "%s, %d THÁNG %d",
                getVietnameseDayOfWeek(selectedCal.get(Calendar.DAY_OF_WEEK)),
                selectedCal.get(Calendar.DAY_OF_MONTH), selectedCal.get(Calendar.MONTH) + 1));

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM", Locale.getDefault());
        tvTodayDate.setText(sdf.format(selectedCal.getTime()));

        weekDaysRow.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < 7; i++) {
            final Calendar dayCal = (Calendar) currentWeekStart.clone();
            dayCal.add(Calendar.DAY_OF_MONTH, i);
            View itemView = inflater.inflate(R.layout.item_habit_calendar_day, weekDaysRow, false);
            LinearLayout dayCard = itemView.findViewById(R.id.dayCard);
            TextView tvDayNumber = itemView.findViewById(R.id.tvDayNumber);
            ImageView ivMascot = itemView.findViewById(R.id.ivMascot);
            tvDayNumber.setText(String.valueOf(dayCal.get(Calendar.DAY_OF_MONTH)));

            boolean isSelected = isSameDay(dayCal, selectedCal);
            boolean isPast = dayCal.before(todayCal) && !isSameDay(dayCal, todayCal);
            if (isSelected) {
                dayCard.setBackgroundResource(R.drawable.bg_selected_day);
                tvDayNumber.setTextColor(Color.WHITE);
                ivMascot.setVisibility(View.GONE);
            } else if (isPast) {
                dayCard.setBackgroundResource(R.drawable.bg_past_day_gradient);
                tvDayNumber.setTextColor(Color.parseColor("#263B20"));
                ivMascot.setVisibility(View.VISIBLE);
            } else {
                dayCard.setBackgroundResource(R.drawable.bg_card);
                tvDayNumber.setTextColor(Color.parseColor("#526447"));
                ivMascot.setVisibility(View.GONE);
            }
            itemView.setOnClickListener(v -> {
                selectedCal = (Calendar) dayCal.clone();
                renderHabitWeek();
                onDateSelected(selectedCal);
            });
            weekDaysRow.addView(itemView);
        }
    }

    private void onDateSelected(Calendar date) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        Toast.makeText(this, "Đã chọn " + sdf.format(date.getTime()), Toast.LENGTH_SHORT).show();
    }

    private void setupHabitActions() {
        ImageButton btnNotification = findViewById(R.id.btnNotification);
        if (btnNotification != null) {
            btnNotification.setOnClickListener(v -> Toast.makeText(this, "Chưa có thông báo mới", Toast.LENGTH_SHORT).show());
        }
        View btnCreateHabit = findViewById(R.id.btnCreateHabit);
        if (btnCreateHabit != null) {
            btnCreateHabit.setOnClickListener(v -> Toast.makeText(this, "Mở màn hình tạo thói quen", Toast.LENGTH_SHORT).show());
        }

        View.OnClickListener addWater = v -> {
            waterMl += 200;
            setCheckedSafe(checkWater, waterMl >= waterGoalMl);
            renderHabitState();
        };
        if (btnWaterAction != null) btnWaterAction.setOnClickListener(addWater);
        if (btnDrinkIconAdd != null) btnDrinkIconAdd.setOnClickListener(addWater);

        if (btnReadingAction != null) btnReadingAction.setOnClickListener(v -> showReadingTimerDialog());
        if (btnWalkingAction != null) btnWalkingAction.setOnClickListener(v -> showStepSyncDialog());
        if (btnSleepAction != null) {
            btnSleepAction.setOnClickListener(v -> new TimePickerDialog(this, (view, h, m) -> {
                sleepHour = h;
                sleepMinute = m;
                setCheckedSafe(checkSleep, true);
                renderHabitState();
            }, sleepHour, sleepMinute, true).show());
        }

        View btnWriteJournal = findViewById(R.id.btnWriteJournal);
        if (btnWriteJournal != null) {
            btnWriteJournal.setOnClickListener(v -> Toast.makeText(this, "Mở trình viết nhật ký", Toast.LENGTH_SHORT).show());
        }
    }

    private void showReadingTimerDialog() {
        final TextView tvTimer = new TextView(this);
        tvTimer.setPadding(40, 32, 40, 16);
        tvTimer.setTextSize(28f);
        tvTimer.setGravity(android.view.Gravity.CENTER);
        tvTimer.setText(String.format(Locale.getDefault(), "%02d:%02d", remainingMillis / 60000L, (remainingMillis / 1000L) % 60L));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Đồng hồ đọc sách")
                .setView(tvTimer)
                .setPositiveButton("Bắt đầu / Dừng", null)
                .setNeutralButton("+5 phút", (d, w) -> {
                    readingMinutes += 5;
                    setCheckedSafe(checkReading, readingMinutes >= readingGoal);
                    renderHabitState();
                })
                .setNegativeButton("Đóng", (d, w) -> stopTimer())
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (isTimerRunning) {
                stopTimer();
            } else {
                isTimerRunning = true;
                readingTimer = new CountDownTimer(remainingMillis, 1000L) {
                    @Override public void onTick(long ms) {
                        remainingMillis = ms;
                        tvTimer.setText(String.format(Locale.getDefault(), "%02d:%02d", ms / 60000L, (ms / 1000L) % 60L));
                    }
                    @Override public void onFinish() {
                        isTimerRunning = false;
                        readingMinutes = Math.max(readingMinutes, readingGoal);
                        setCheckedSafe(checkReading, true);
                        renderHabitState();
                        dialog.dismiss();
                    }
                }.start();
            }
        }));
        dialog.show();
    }

    private void stopTimer() {
        isTimerRunning = false;
        if (readingTimer != null) readingTimer.cancel();
    }

    private void showStepSyncDialog() {
        String[] sources = {"Health Connect", "Apple Health", "Strava"};
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(walkingSteps));

        new AlertDialog.Builder(this)
                .setTitle("Đồng bộ bước chân")
                .setSingleChoiceItems(sources, 0, (d, which) -> stepSource = sources[which])
                .setView(input)
                .setPositiveButton("Cập nhật", (d, w) -> {
                    try {
                        walkingSteps = Math.max(0, Integer.parseInt(input.getText().toString().trim()));
                    } catch (NumberFormatException ignored) {}
                    setCheckedSafe(checkWalking, walkingSteps >= walkingGoal);
                    renderHabitState();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void renderHabitState() {
        if (tvWaterProgress != null) tvWaterProgress.setText(String.format(Locale.getDefault(), "%,d ml", waterMl));
        if (tvDrinkTarget != null) tvDrinkTarget.setText(String.format(Locale.getDefault(), "%d ml", waterGoalMl));
        if (progressDrinkRing != null) progressDrinkRing.setProgress(Math.min(100, (waterMl * 100) / waterGoalMl));
        if (tvReadingProgress != null) tvReadingProgress.setText(String.format(Locale.getDefault(), "%d / %d phút", readingMinutes, readingGoal));
        if (tvWalkingProgress != null) tvWalkingProgress.setText(String.format(Locale.getDefault(), "%,d bước", walkingSteps));
        if (tvSleepTime != null) tvSleepTime.setText(String.format(Locale.getDefault(), "%02d:%02d", sleepHour, sleepMinute));

        int done = 0, total = 0;
        for (CheckBox cb : new CheckBox[]{checkWater, checkReading, checkWalking, checkSleep}) {
            if (cb != null) { total++; if (cb.isChecked()) done++; }
        }
        int pct = total == 0 ? 0 : (done * 100) / total;
        if (tvCompletedSummary != null) tvCompletedSummary.setText(done + "/" + total + " thói quen");
        if (tvProgressPercent != null) tvProgressPercent.setText(pct + "%");
        if (progressToday != null) progressToday.setProgress(pct);
        if (tvChecklistSubtitle != null) tvChecklistSubtitle.setText("Checklist hôm nay • " + done + " việc đã xong");
    }

    private void setCheckedSafe(CheckBox cb, boolean checked) {
        if (cb != null) cb.setChecked(checked);
    }
    private void markHabit(String key, CheckBox cb, boolean checked) {
        setCheckedSafe(cb, checked);
        StreakStore.get(this).setChallengeDay(key, StreakStore.today(), checked);
    }

    private void setupMoodListeners() {
        bindMood(R.id.moodVerySad, "Rất buồn");
        bindMood(R.id.moodSad, "Buồn");
        bindMood(R.id.moodNormal, "Bình thường");
        bindMood(R.id.moodHappy, "Vui");
        bindMood(R.id.moodGreat, "Tuyệt vời");
    }

    private void bindMood(int viewId, String label) {
        View view = findViewById(viewId);
        if (view != null && tvMoodStatus != null) {
            view.setOnClickListener(v -> tvMoodStatus.setText(label));
        }
    }

    private static Calendar getStartOfDay(Calendar src) {
        Calendar cal = (Calendar) src.clone();
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0);
        return cal;
    }

    private static Calendar getMondayOfWeek(Calendar src) {
        Calendar cal = getStartOfDay(src);
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        cal.add(Calendar.DAY_OF_MONTH, dow == Calendar.SUNDAY ? -6 : (Calendar.MONDAY - dow));
        return cal;
    }

    private static boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private String getVietnameseDayOfWeek(int dow) {
        switch (dow) {
            case Calendar.MONDAY: return "THỨ HAI";
            case Calendar.TUESDAY: return "THỨ BA";
            case Calendar.WEDNESDAY: return "THỨ TƯ";
            case Calendar.THURSDAY: return "THỨ NĂM";
            case Calendar.FRIDAY: return "THỨ SÁU";
            case Calendar.SATURDAY: return "THỨ BẢY";
            default: return "CHỦ NHẬT";
        }
    }
}