package vn.edu.hau.habit;

import android.app.TimePickerDialog;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.CountDownTimer;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Set;

public class MainHabitActivity extends AppCompatActivity {
    private LinearLayout habitListContainer;
    private String sessionUserId;
    private String coreWaterHabitId, coreReadingHabitId, coreWalkingHabitId;

    private LinearLayout weekDaysRow;
    private TextView tvCalendarMonth, tvCurrentDate, tvTodayDate, btnPreviousMonth, btnNextMonth;

    // Habit Cards & Water Ring
    private View habitWater, btnDrinkIconAdd;
    private LinearLayout habitReading, habitWalking, habitSleep;
    private CircularProgressIndicator progressDrinkRing;
    private CircularProgressIndicator progressWalkingRing;
    private TextView tvWaterProgress, tvDrinkTarget, tvReadingProgress, tvWalkingProgress, tvSleepTime;
    private TextView tvReadingSubtitle;
    private TextView btnWaterAction, btnReadingAction, btnWalkingAction, btnSleepAction;

    // Progress, Checklist & Mood
    private TextView tvCompletedSummary, tvProgressPercent, tvChecklistSubtitle, tvMoodStatus;
    private ProgressBar progressToday;
    private CheckBox checkWater, checkReading, checkWalking, checkSleep;

    private int waterMl = 0;
    private int waterGoalMl = 2000;
    private int readingMinutes = 0, readingGoal = 20;
    private CountDownTimer readingTimer;
    private long remainingMillis = 20 * 60 * 1000L;
    private long readingAccumulatedMillis = 0L;
    private long readingTimerStartedAt = 0L;
    private boolean isTimerRunning = false;
    private String loadedProgressDate;

    private int walkingSteps = 0, walkingGoal = 6000;
    private String stepSource = "Health Connect";
    private ActivityResultLauncher<Set<String>> stepPermissionLauncher;
    private final Handler stepSyncHandler = new Handler(Looper.getMainLooper());
    private final Runnable periodicStepSync = new Runnable() {
        @Override public void run() {
            syncStepsFromHealthConnect();
            stepSyncHandler.postDelayed(this, 60_000L);
        }
    };
    private int sleepHour = 22, sleepMinute = 30;

    private final Calendar todayCal = getStartOfDay(Calendar.getInstance());
    private Calendar selectedCal = (Calendar) todayCal.clone();
    private Calendar currentWeekStart = getMondayOfWeek(todayCal);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        stepPermissionLauncher = registerForActivityResult(HealthConnectSteps.permissionContract(), granted -> {
            if (granted != null && granted.containsAll(HealthConnectSteps.requiredPermissions())) {
                if (btnWalkingAction != null) btnWalkingAction.setText("Tự đồng bộ");
                syncStepsFromHealthConnect();
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("KaPiPii chưa được cấp quyền")
                        .setMessage("Trong Health Connect, mở Quyền ứng dụng → KaPiPii → cho phép đọc Bước chân. Samsung Health cần bật quyền ghi Bước chân để có dữ liệu nguồn.")
                        .setPositiveButton("Mở Health Connect", (dialog, which) -> {
                            try { Intent settings = HealthConnectSteps.settingsIntent(this); if (settings != null) startActivity(settings); else Toast.makeText(this, "Mở ứng dụng Health Connect từ Cài đặt Android.", Toast.LENGTH_LONG).show(); }
                            catch (Exception e) { Toast.makeText(this, "Không mở được Health Connect trên thiết bị này.", Toast.LENGTH_LONG).show(); }
                        })
                        .setNegativeButton("Đóng", null).show();
            }
        });
        setContentView(R.layout.activity_main_habit);
        sessionUserId = getSharedPreferences("auth_session", MODE_PRIVATE).getString("user_id", null);
        loadHabitGoals();
        ensureCoreHabits();
        loadTodayProgress();

        initViews();
        setupHabitCardMeshes();
        setupCalendarControls();
        setupHabitActions();
        setupMoodListeners();
        renderMoodHistory();
        habitListContainer = findViewById(R.id.habitListContainer);
        refreshStoredHabits();
        renderHabitWeek();
        renderHabitState();

        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, true);
        NavHelper.bind(this, R.id.navHabit, MainHabitActivity.class, false);
        NavHelper.bind(this, R.id.navAi, MainAiActivity.class, true);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);
        NavHelper.bind(this, R.id.navProfile, AccountActivity.class, false);

    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
    }

    @Override protected void onResume(){
        super.onResume();
        String today=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date());
        if(loadedProgressDate!=null&&!loadedProgressDate.equals(today)){stopTimer();loadTodayProgress();}
        loadHabitGoals();
        renderHabitState();
        if(habitListContainer!=null)refreshStoredHabits();
        refreshJournalList();
        syncStepsFromHealthConnect();
        stepSyncHandler.removeCallbacks(periodicStepSync);
        stepSyncHandler.postDelayed(periodicStepSync,60_000L);
    }

    @Override protected void onPause(){
        stepSyncHandler.removeCallbacks(periodicStepSync);
        super.onPause();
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
        progressWalkingRing = findViewById(R.id.progressWalkingRing);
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
        tvReadingSubtitle=findViewById(R.id.tvReadingSubtitle);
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
                if(isPast){setMoodIconForCompletion(ivMascot,getDayCompletionPercent(dayCal));ivMascot.setVisibility(View.VISIBLE);}else ivMascot.setVisibility(View.GONE);
            } else if (isPast) {
                dayCard.setBackgroundResource(R.drawable.bg_past_day_gradient);
                tvDayNumber.setTextColor(Color.parseColor("#263B20"));
                setMoodIconForCompletion(ivMascot,getDayCompletionPercent(dayCal));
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

    private int getDayCompletionPercent(Calendar date){
        String key=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(date.getTime());
        android.content.SharedPreferences p=getSharedPreferences("habit_daily_progress",MODE_PRIVATE);
        int total=3,done=0;
        if(sessionUserId!=null&&coreWaterHabitId!=null){DatabaseHelper db=new DatabaseHelper(this);if(db.getDailyHabitValue(coreWaterHabitId,key)>=waterGoalMl)done++;if(db.getDailyHabitValue(coreReadingHabitId,key)>=readingGoal*60_000L)done++;if(db.getDailyHabitValue(coreWalkingHabitId,key)>=walkingGoal)done++;db.close();}
        else {if(p.getInt(key+"_water",0)>=waterGoalMl)done++;if(p.getLong(key+"_reading_ms",0)>=readingGoal*60_000L)done++;if(p.getInt(key+"_steps",0)>=walkingGoal)done++;}
        if(sessionUserId!=null){DatabaseHelper db=new DatabaseHelper(this);for(DatabaseHelper.HabitRow habit:db.getHabitsForUser(sessionUserId)){if(!"active".equals(habit.status)||key.compareTo(habit.startDate)<0)continue;int dow=date.get(Calendar.DAY_OF_WEEK);int bit=1<<(dow==Calendar.SUNDAY?6:dow-2);if("weekly".equals(habit.cadence)&&(habit.weekdaysMask&bit)==0)continue;total++;if(db.hasCheckIn(habit.id,key))done++;}db.close();}
        return total==0?0:done*100/total;
    }

    private void setMoodIconForCompletion(ImageView icon,int percent){int resource;if(percent==0||percent<25)resource=R.drawable.ic_mood_sad;else if(percent<50)resource=R.drawable.ic_mood_normal;else if(percent<75)resource=R.drawable.ic_mood_happy;else resource=R.drawable.ic_mood_great;icon.setImageResource(resource);icon.setContentDescription("Hoàn thành "+percent+" phần trăm");}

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
            btnCreateHabit.setOnClickListener(v -> startActivity(new Intent(this, CreateHabitActivity.class)));
        }
        View btnEditGoals=findViewById(R.id.btnEditHabitGoals);if(btnEditGoals!=null)btnEditGoals.setOnClickListener(v->showHabitGoalsDialog());

        View.OnClickListener addWater = v -> {
            waterMl += 200;
            saveTodayProgress();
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
                String suffix=sessionUserId==null?"guest":sessionUserId;getSharedPreferences("habit_goals",MODE_PRIVATE).edit().putInt(suffix+"_sleep_hour",h).putInt(suffix+"_sleep_minute",m).apply();
                setCheckedSafe(checkSleep, true);
                renderHabitState();

            }, sleepHour, sleepMinute, true).show());
        }

        View btnWriteJournal = findViewById(R.id.btnWriteJournal);
        if (btnWriteJournal != null) {
            btnWriteJournal.setOnClickListener(v -> startActivity(new Intent(this, JournalActivity.class)));
        }
    }

    private void loadHabitGoals(){String suffix=sessionUserId==null?"guest":sessionUserId;android.content.SharedPreferences p=getSharedPreferences("habit_goals",MODE_PRIVATE);waterGoalMl=p.getInt(suffix+"_water_goal",2000);readingGoal=p.getInt(suffix+"_reading_goal",20);walkingGoal=p.getInt(suffix+"_walking_goal",6000);sleepHour=p.getInt(suffix+"_sleep_hour",22);sleepMinute=p.getInt(suffix+"_sleep_minute",30);remainingMillis=Math.max(0,readingGoal*60_000L-readingAccumulatedMillis);}

    private void ensureCoreHabits() {
        if (sessionUserId == null) return;
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
        DatabaseHelper db = new DatabaseHelper(this);
        try {
            coreWaterHabitId = DatabaseHelper.coreHabitId(sessionUserId, "water");
            coreReadingHabitId = DatabaseHelper.coreHabitId(sessionUserId, "reading");
            coreWalkingHabitId = DatabaseHelper.coreHabitId(sessionUserId, "walking");
            waterGoalMl = (int) Math.round(db.ensureCoreHabit(sessionUserId, "water", "Uống nước", "Sức khỏe", "quantity", waterGoalMl, "ml", today));
            readingGoal = (int) Math.round(db.ensureCoreHabit(sessionUserId, "reading", "Đọc sách", "Học tập", "duration", readingGoal, "phút", today));
            walkingGoal = (int) Math.round(db.ensureCoreHabit(sessionUserId, "walking", "Đi bộ", "Sức khỏe", "quantity", walkingGoal, "bước", today));
        } finally { db.close(); }
    }

    private void showHabitGoalsDialog(){
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dpToPx(20),dpToPx(8),dpToPx(20),0);
        EditText water=new EditText(this);water.setInputType(InputType.TYPE_CLASS_NUMBER);water.setHint("Uống nước mỗi ngày (ml)");water.setText(String.valueOf(waterGoalMl));form.addView(water);
        EditText reading=new EditText(this);reading.setInputType(InputType.TYPE_CLASS_NUMBER);reading.setHint("Đọc sách mỗi ngày (phút)");reading.setText(String.valueOf(readingGoal));form.addView(reading);
        EditText walking=new EditText(this);walking.setInputType(InputType.TYPE_CLASS_NUMBER);walking.setHint("Đi bộ mỗi ngày (bước)");walking.setText(String.valueOf(walkingGoal));form.addView(walking);
        TextView sleep=new TextView(this);sleep.setText("Giờ nhắc đi ngủ: "+String.format(Locale.getDefault(),"%02d:%02d",sleepHour,sleepMinute));sleep.setTextColor(Color.rgb(49,85,28));sleep.setPadding(0,dpToPx(12),0,dpToPx(12));form.addView(sleep);sleep.setOnClickListener(v->new TimePickerDialog(this,(picker,h,m)->{sleepHour=h;sleepMinute=m;sleep.setText("Giờ nhắc đi ngủ: "+String.format(Locale.getDefault(),"%02d:%02d",h,m));},sleepHour,sleepMinute,true).show());
        new AlertDialog.Builder(this).setTitle("Chỉnh mục tiêu từng mục").setView(form).setNegativeButton("Hủy",null).setPositiveButton("Lưu",(d,w)->{try{int newWater=Integer.parseInt(water.getText().toString()),newReading=Integer.parseInt(reading.getText().toString()),newWalking=Integer.parseInt(walking.getText().toString());if(newWater<1||newReading<1||newWalking<1)throw new NumberFormatException();waterGoalMl=newWater;readingGoal=newReading;walkingGoal=newWalking;String suffix=sessionUserId==null?"guest":sessionUserId;getSharedPreferences("habit_goals",MODE_PRIVATE).edit().putInt(suffix+"_water_goal",waterGoalMl).putInt(suffix+"_reading_goal",readingGoal).putInt(suffix+"_walking_goal",walkingGoal).putInt(suffix+"_sleep_hour",sleepHour).putInt(suffix+"_sleep_minute",sleepMinute).apply();if(sessionUserId!=null){DatabaseHelper db=new DatabaseHelper(this);db.updateHabitGoal(sessionUserId,coreWaterHabitId,waterGoalMl);db.updateHabitGoal(sessionUserId,coreReadingHabitId,readingGoal);db.updateHabitGoal(sessionUserId,coreWalkingHabitId,walkingGoal);db.close();}remainingMillis=Math.max(0,readingGoal*60_000L-readingAccumulatedMillis);renderHabitState();}catch(Exception e){Toast.makeText(this,"Mục tiêu cần là số lớn hơn 0",Toast.LENGTH_LONG).show();}}).show();
    }

    private void showCreateHabitDialog() {
        EditText title = new EditText(this); title.setHint("Tên thói quen");
        EditText category = new EditText(this); category.setHint("Danh mục");
        EditText goal = new EditText(this); goal.setHint("Mục tiêu (số lượng / phút)"); goal.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner goalType=new Spinner(this); goalType.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Hoàn thành","Số lượng","Thời lượng"}));
        CheckBox[] days=new CheckBox[7];String[] dayNames={"T2","T3","T4","T5","T6","T7","CN"};
        LinearLayout form = new LinearLayout(this); form.setPadding(32,12,32,0); form.setOrientation(LinearLayout.VERTICAL); form.addView(title); form.addView(category);form.addView(goalType);form.addView(goal);
        TextView scheduleLabel=new TextView(this);scheduleLabel.setText("Chọn ngày lặp (để trống = hằng ngày)");form.addView(scheduleLabel);
        LinearLayout dayRow=new LinearLayout(this);for(int i=0;i<7;i++){days[i]=new CheckBox(this);days[i].setText(dayNames[i]);days[i].setTextSize(11);dayRow.addView(days[i]);}form.addView(dayRow);
        new AlertDialog.Builder(this).setTitle("Tạo thói quen").setView(form)
                .setNegativeButton("Hủy",null).setPositiveButton("Lưu",(d,w)->{
                    String name=title.getText().toString().trim();
                    if(name.isEmpty() || sessionUserId==null){ Toast.makeText(this,"Nhập tên và đăng nhập lại",Toast.LENGTH_SHORT).show(); return; }
                    int mask=0;for(int i=0;i<7;i++)if(days[i].isChecked())mask|=1<<i;
                    String cadence=mask==0?"daily":"weekly";if(mask==0)mask=127;
                    String[] goalTypes={"completion","quantity","duration"};Double target=null;try{if(goalType.getSelectedItemPosition()>0)target=Double.parseDouble(goal.getText().toString());}catch(Exception ignored){}
                    if(goalType.getSelectedItemPosition()>0&&target==null){Toast.makeText(this,"Nhập mục tiêu hợp lệ",Toast.LENGTH_SHORT).show();return;}
                    DatabaseHelper db=new DatabaseHelper(this);
                    db.insertHabit(sessionUserId,name,category.getText().toString().trim(),goalTypes[goalType.getSelectedItemPosition()],target,goalType.getSelectedItemPosition()==2?"phút":"lần",new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date()),cadence,mask);
                    db.close(); refreshStoredHabits();
                }).show();
    }

    private void refreshStoredHabits() {
        if (habitListContainer==null || sessionUserId==null) return;
        DatabaseHelper db=new DatabaseHelper(this);
        for(int i=habitListContainer.getChildCount()-1;i>=0;i--){View child=habitListContainer.getChildAt(i);if("stored-habit".equals(child.getTag()))habitListContainer.removeViewAt(i);}
        java.util.List<DatabaseHelper.HabitRow> rows=db.getHabitsForUser(sessionUserId);
        String today=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date());
        for(int i=rows.size()-1;i>=0;i--){
            DatabaseHelper.HabitRow h=rows.get(i);
            LinearLayout card=new LinearLayout(this); card.setPadding(16,12,12,12); card.setGravity(android.view.Gravity.CENTER_VERTICAL); card.setBackgroundResource(R.drawable.bg_soft_card);
            card.setTag("stored-habit");
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.bottomMargin=dpToPx(8); card.setLayoutParams(cp);
            CheckBox done=new CheckBox(this); done.setChecked(db.hasCheckIn(h.id,today)); done.setEnabled("active".equals(h.status));
            TextView label=new TextView(this);
            String goalText = h.goalValue == null ? "" : " • Mục tiêu: " + java.text.NumberFormat.getNumberInstance(Locale.getDefault()).format(h.goalValue) + (h.unit == null || h.unit.isEmpty() ? "" : " " + h.unit);
            label.setText(h.title + goalText + "  •  " + ("paused".equals(h.status) ? "Đang tạm dừng" : "Đang hoạt động"));
            label.setTextColor(Color.rgb(38,59,32)); label.setTextSize(14); label.setPadding(8,0,0,0);
            card.addView(done); card.addView(label,new LinearLayout.LayoutParams(0,-2,1));
            done.setOnCheckedChangeListener((button,checked)->{ DatabaseHelper actionDb=new DatabaseHelper(this); boolean ok=actionDb.toggleCheckIn(sessionUserId,h.id,today,checked); if(!ok){button.setChecked(!checked);Toast.makeText(this,"Không thể ghi nhận: đã check-in hoặc thói quen chưa đến hạn",Toast.LENGTH_SHORT).show();} updateStoredSummary(rows,actionDb,today); actionDb.close(); });
            card.setOnLongClickListener(v->{ String[] actions={"Chi tiết / lịch sử / Streak","Sửa tên","Tạm dừng / kích hoạt lại","Lưu trữ","Đặt nhắc nhở","Xóa thói quen"}; new AlertDialog.Builder(this).setTitle(h.title).setItems(actions,(dialog,which)->{ if(which==0){java.util.List<String> dates=db.getCheckInDates(sessionUserId,h.id);int[] streak=db.getStreaks(sessionUserId,h.id,h.cadence,h.weekdaysMask,h.startDate);String history=dates.isEmpty()?"Chưa có check-in":android.text.TextUtils.join("\n",dates);new AlertDialog.Builder(this).setTitle("Streak hiện tại: "+streak[0]+" ngày • tốt nhất: "+streak[1]+" ngày").setMessage("Lịch sử check-in:\n"+history).setPositiveButton("Đóng",null).show();}else if(which==1){ EditText input=new EditText(this);input.setText(h.title);new AlertDialog.Builder(this).setTitle("Sửa tên").setView(input).setNegativeButton("Hủy",null).setPositiveButton("Lưu",(x,y)->{db.editHabit(sessionUserId,h.id,input.getText().toString(),h.category==null?"":h.category);refreshStoredHabits();}).show();}else if(which==4){showReminderDialog(h);}else if(which==5){new AlertDialog.Builder(this).setTitle("Xóa thói quen?").setMessage("Thói quen và toàn bộ check-in, nhắc nhở liên quan sẽ bị xóa vĩnh viễn.").setNegativeButton("Hủy",null).setPositiveButton("Xóa",(x,y)->{cancelHabitReminder(h.id);db.deleteHabit(sessionUserId,h.id);refreshStoredHabits();}).show();} else {db.setHabitStatus(sessionUserId,h.id,which==3?"archived":("paused".equals(h.status)?"active":"paused"));refreshStoredHabits();}}).show();return true; });
            habitListContainer.addView(card,0);
        }
        updateStoredSummary(rows,db,today); db.close();
    }

    private void refreshJournalList(){View first=findViewById(R.id.journalItem1);View second=findViewById(R.id.journalItem2);View empty=findViewById(R.id.tvJournalEmpty);if(sessionUserId==null){if(first!=null)first.setVisibility(View.GONE);if(second!=null)second.setVisibility(View.GONE);if(empty!=null)empty.setVisibility(View.VISIBLE);return;}DatabaseHelper db=new DatabaseHelper(this);java.util.List<DatabaseHelper.JournalRow> rows;try{rows=db.getRecentJournals(sessionUserId,2);}catch(Exception e){rows=java.util.Collections.emptyList();Toast.makeText(this,"Chưa đọc được nhật ký đã lưu",Toast.LENGTH_SHORT).show();}finally{db.close();}if(rows.isEmpty()){if(first!=null)first.setVisibility(View.GONE);if(second!=null)second.setVisibility(View.GONE);if(empty!=null)empty.setVisibility(View.VISIBLE);return;}if(empty!=null)empty.setVisibility(View.GONE);setJournalRow(1,rows.get(0));if(rows.size()>1)setJournalRow(2,rows.get(1));else if(second!=null)second.setVisibility(View.GONE);}

    private void setJournalRow(int index,DatabaseHelper.JournalRow row){TextView title=findViewById(index==1?R.id.tvJournalTitle1:R.id.tvJournalTitle2);TextView body=findViewById(index==1?R.id.tvJournalContent1:R.id.tvJournalContent2);TextView date=findViewById(index==1?R.id.tvJournalDate1:R.id.tvJournalDate2);ImageView moodIcon=findViewById(index==1?R.id.imgJournalMood1:R.id.imgJournalMood2);View item=findViewById(index==1?R.id.journalItem1:R.id.journalItem2);if(title!=null)title.setText(row.title);if(body!=null)body.setText(row.body.isEmpty()?"(Không có nội dung)":row.body);if(date!=null){String dateText=row.date==null?"":row.date;try{dateText=new SimpleDateFormat("dd/MM",Locale.getDefault()).format(new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(row.date));}catch(Exception ignored){}String mood=getSharedPreferences("habit_moods",MODE_PRIVATE).getString(row.date,null);String[] codes={"very_sad","sad","normal","happy","great"};String[] names={"Rất buồn","Buồn","Bình thường","Vui","Tuyệt vời"};int[] icons={R.drawable.ic_mood_very_sad,R.drawable.ic_mood_sad,R.drawable.ic_mood_normal,R.drawable.ic_mood_happy,R.drawable.ic_mood_great};for(int i=0;i<codes.length;i++)if(codes[i].equals(mood)){dateText+=" • "+names[i];if(moodIcon!=null){moodIcon.setImageResource(icons[i]);moodIcon.setVisibility(View.VISIBLE);}}if(moodIcon!=null&&mood==null)moodIcon.setVisibility(View.INVISIBLE);date.setText(dateText);}if(item!=null)item.setVisibility(View.VISIBLE);}

    private void updateStoredSummary(java.util.List<DatabaseHelper.HabitRow> rows,DatabaseHelper db,String date){
        updateDailyProgressSummary(date);
    }

    private void updateDailyProgressSummary(String date){
        int done=0,total=3;
        if(waterMl>=waterGoalMl)done++;
        if(readingAccumulatedMillis>=readingGoal*60_000L)done++;
        if(walkingSteps>=walkingGoal)done++;
        if(sessionUserId!=null){DatabaseHelper db=new DatabaseHelper(this);Calendar day=Calendar.getInstance();try{day.setTime(new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(date));}catch(Exception ignored){}for(DatabaseHelper.HabitRow habit:db.getHabitsForUser(sessionUserId)){if(!"active".equals(habit.status)||habit.startDate==null||date.compareTo(habit.startDate)<0)continue;int dow=day.get(Calendar.DAY_OF_WEEK);int bit=1<<(dow==Calendar.SUNDAY?6:dow-2);if("weekly".equals(habit.cadence)&&(habit.weekdaysMask&bit)==0)continue;total++;if(db.hasCheckIn(habit.id,date))done++;}db.close();}
        int percent=total==0?0:Math.min(100,done*100/total);
        if(tvCompletedSummary!=null)tvCompletedSummary.setText(done+"/"+total+" thói quen");
        if(tvProgressPercent!=null)tvProgressPercent.setText(percent+"%");
        if(progressToday!=null)progressToday.setProgress(percent);
        if(tvChecklistSubtitle!=null)tvChecklistSubtitle.setText("Đã hoàn thành hôm nay • "+done+" việc");
    }

    private int dpToPx(int dp) { return Math.round(dp * getResources().getDisplayMetrics().density); }

    private void cancelHabitReminder(String habitId){ReminderScheduler.cancel(this,habitId);}

    private void showReminderDialog(DatabaseHelper.HabitRow habit){
        Calendar now=Calendar.getInstance();new TimePickerDialog(this,(picker,hour,minute)->{
            int mask="weekly".equals(habit.cadence)?habit.weekdaysMask:127;
            int id=ReminderScheduler.notificationId(habit.id);
            String time=String.format(Locale.US,"%02d:%02d",hour,minute);
            DatabaseHelper db=new DatabaseHelper(this);
            try{db.saveReminder(habit.id,time,mask,id);}finally{db.close();}
            ReminderScheduler.schedule(this,habit.id,habit.title,time,mask,id);
            if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},41);
                Toast.makeText(this,"Đã lưu giờ nhắc. Hãy cho phép thông báo để nhận lời nhắc.",Toast.LENGTH_LONG).show();
            }else Toast.makeText(this,"Đã lưu nhắc nhở",Toast.LENGTH_SHORT).show();
        },now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE),true).show();
    }

    private void showReadingTimerDialog() {
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setGravity(android.view.Gravity.CENTER_HORIZONTAL);content.setPadding(dpToPx(20),dpToPx(12),dpToPx(20),dpToPx(8));
        TextView caption=new TextView(this);caption.setText("Thời gian đọc hôm nay");caption.setTextColor(Color.rgb(82,100,71));caption.setTextSize(14);caption.setGravity(android.view.Gravity.CENTER);content.addView(caption,new LinearLayout.LayoutParams(-1,dpToPx(32)));
        FrameLayout circle=new FrameLayout(this);LinearLayout.LayoutParams circleParams=new LinearLayout.LayoutParams(dpToPx(220),dpToPx(220));circleParams.topMargin=dpToPx(10);content.addView(circle,circleParams);
        CircularProgressIndicator ring=new CircularProgressIndicator(this);ring.setMax(100);ring.setIndicatorSize(dpToPx(210));ring.setTrackThickness(dpToPx(12));ring.setTrackColor(0xffe4e9d6);ring.setIndicatorColor(0xff7b6bd6);ring.setProgress((int)Math.min(100,readingAccumulatedMillis*100/(readingGoal*60_000L)));FrameLayout.LayoutParams ringParams=new FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER);circle.addView(ring,ringParams);
        LinearLayout center=new LinearLayout(this);center.setOrientation(LinearLayout.VERTICAL);center.setGravity(android.view.Gravity.CENTER);FrameLayout.LayoutParams centerParams=new FrameLayout.LayoutParams(dpToPx(150),dpToPx(150),android.view.Gravity.CENTER);circle.addView(center,centerParams);
        TextView timerText=new TextView(this);timerText.setText(formatDuration(Math.max(0,readingGoal*60_000L-readingAccumulatedMillis)));timerText.setTextColor(Color.rgb(39,45,62));timerText.setTextSize(30);timerText.setTypeface(null,android.graphics.Typeface.BOLD);timerText.setGravity(android.view.Gravity.CENTER);center.addView(timerText);
        TextView focusLabel=new TextView(this);focusLabel.setText("ĐỌC SÁCH");focusLabel.setTextColor(Color.rgb(104,112,128));focusLabel.setTextSize(11);center.addView(focusLabel);
        TextView startButton=new TextView(this);startButton.setGravity(android.view.Gravity.CENTER);startButton.setTextColor(Color.WHITE);startButton.setTextSize(15);startButton.setTypeface(null,android.graphics.Typeface.BOLD);startButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff7968d4));startButton.setBackgroundResource(R.drawable.bg_ai_disclaimer);startButton.setText(isTimerRunning?"Tạm dừng":"▶  Bắt đầu");LinearLayout.LayoutParams startParams=new LinearLayout.LayoutParams(-1,dpToPx(48));startParams.topMargin=dpToPx(14);content.addView(startButton,startParams);
        TextView closeButton=new TextView(this);closeButton.setText("Đóng");closeButton.setGravity(android.view.Gravity.CENTER);closeButton.setTextColor(Color.rgb(82,100,71));closeButton.setTextSize(14);LinearLayout.LayoutParams closeParams=new LinearLayout.LayoutParams(-1,dpToPx(42));content.addView(closeButton,closeParams);

        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Đồng hồ tập trung").setView(content).create();
        startButton.setOnClickListener(v->{if(isTimerRunning){stopTimer();startButton.setText("▶  Tiếp tục");timerText.setText(formatDuration(Math.max(0,readingGoal*60_000L-readingAccumulatedMillis)));ring.setProgress((int)Math.min(100,readingAccumulatedMillis*100/(readingGoal*60_000L)));}else{remainingMillis=Math.max(0,readingGoal*60_000L-readingAccumulatedMillis);if(remainingMillis==0){dialog.dismiss();return;}isTimerRunning=true;readingTimerStartedAt=System.currentTimeMillis();startButton.setText("Tạm dừng");readingTimer=new CountDownTimer(remainingMillis,1000){@Override public void onTick(long ms){long elapsed=readingAccumulatedMillis+System.currentTimeMillis()-readingTimerStartedAt;timerText.setText(formatDuration(ms));ring.setProgress((int)Math.min(100,elapsed*100/(readingGoal*60_000L)));}@Override public void onFinish(){isTimerRunning=false;readingAccumulatedMillis=readingGoal*60_000L;readingMinutes=readingGoal;saveTodayProgress();setCheckedSafe(checkReading,true);renderHabitState();timerText.setText("00:00");ring.setProgress(100);startButton.setText("Hoàn thành");}}.start();}});
        closeButton.setOnClickListener(v->{if(isTimerRunning)stopTimer();dialog.dismiss();});dialog.setOnCancelListener(d->{if(isTimerRunning)stopTimer();});dialog.show();
    }

    private void stopTimer() {
        boolean wasRunning=isTimerRunning;isTimerRunning = false;
        if (readingTimer != null) readingTimer.cancel();
        if(wasRunning){readingAccumulatedMillis=Math.min(readingGoal*60_000L,readingAccumulatedMillis+System.currentTimeMillis()-readingTimerStartedAt);readingMinutes=(int)(readingAccumulatedMillis/60_000L);saveTodayProgress();renderHabitState();}
    }

    private void showStepSyncDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Đồng bộ bước chân")
                .setMessage("Habit Tracker sẽ đọc tổng số bước hôm nay từ Health Connect, bao gồm dữ liệu Samsung Health và Galaxy Watch đã đồng bộ.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Kết nối / cập nhật", (dialog, which) -> {
                    if (!HealthConnectSteps.isAvailable(this)) {
                        new AlertDialog.Builder(this)
                                .setTitle("Health Connect chưa sẵn sàng")
                                .setMessage("Hãy cài đặt hoặc cập nhật Health Connect trên điện thoại, rồi thử lại.")
                                .setPositiveButton("Đóng", null).show();
                        return;
                    }
                    stepPermissionLauncher.launch(HealthConnectSteps.requiredPermissions());
                }).show();
    }

    private void syncStepsFromHealthConnect() {
        HealthConnectSteps.readToday(this, new HealthConnectSteps.Callback() {
            @Override public void onSuccess(long steps) {
                walkingSteps = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, steps));
                saveTodayProgress();
                setCheckedSafe(checkWalking, walkingSteps >= walkingGoal);
                renderHabitState();
                if (btnWalkingAction != null) btnWalkingAction.setText("Tự đồng bộ");
            }

            @Override public void onError(String message) { }
            @Override public void onPermissionMissing() { }
        });
    }

    private void renderHabitState() {
        if (tvWaterProgress != null) tvWaterProgress.setText(String.format(Locale.getDefault(), "%,d ml", waterMl));
        if (tvDrinkTarget != null) tvDrinkTarget.setText(String.format(Locale.getDefault(), "%d ml", waterGoalMl));
        if (progressDrinkRing != null) progressDrinkRing.setProgress(Math.min(100, (waterMl * 100) / waterGoalMl));
        if (progressWalkingRing != null) progressWalkingRing.setProgress(Math.min(100,walkingSteps*100/walkingGoal));
        TextView walkingBadge=findViewById(R.id.tvWalkingBadge);if(walkingBadge!=null)walkingBadge.setText(Math.min(100,walkingSteps*100/walkingGoal)+"%");
        boolean readingComplete=readingAccumulatedMillis>=readingGoal*60_000L;
        if(tvReadingProgress!=null)tvReadingProgress.setText(String.format(Locale.getDefault(),"%d phút %02d giây / %d phút",readingAccumulatedMillis/60_000L,(readingAccumulatedMillis/1000L)%60L,readingGoal));
        if(tvReadingSubtitle!=null)tvReadingSubtitle.setVisibility(readingComplete?View.VISIBLE:View.GONE);
        if(btnReadingAction!=null)btnReadingAction.setText(readingComplete?"Đã hoàn thành":(readingAccumulatedMillis>0?"Tiếp tục đọc":"Bắt đầu đọc sách"));
        setCheckedSafe(checkWater,waterMl>=waterGoalMl);setCheckedSafe(checkReading,readingAccumulatedMillis>=readingGoal*60_000L);setCheckedSafe(checkWalking,walkingSteps>=walkingGoal);
        if (tvWalkingProgress != null) tvWalkingProgress.setText(String.format(Locale.getDefault(), "%,d bước", walkingSteps));
        TextView walkingSub=findViewById(R.id.tvWalkingSub);if(walkingSub!=null)walkingSub.setText(String.format(Locale.getDefault(),"%.1f km / %,d bước",walkingSteps*0.0007f,walkingGoal));
        if (tvSleepTime != null) tvSleepTime.setText(String.format(Locale.getDefault(), "%02d:%02d", sleepHour, sleepMinute));

        updateDailyProgressSummary(new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date()));
    }

    private void loadTodayProgress(){
        String date=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date());
        loadedProgressDate=date;
        android.content.SharedPreferences p=getSharedPreferences("habit_daily_progress",MODE_PRIVATE);
        if(sessionUserId!=null&&coreWaterHabitId!=null){
            DatabaseHelper db=new DatabaseHelper(this);
            double storedWater=db.getDailyHabitValue(coreWaterHabitId,date);
            double storedSteps=db.getDailyHabitValue(coreWalkingHabitId,date);
            double storedReading=db.getDailyHabitValue(coreReadingHabitId,date);
            int oldWater=p.getInt(date+"_water",0);int oldSteps=p.getInt(date+"_steps",0);long oldReading=p.getLong(date+"_reading_ms",0);
            if(storedWater==0&&oldWater>0){storedWater=oldWater;db.saveDailyHabitValue(coreWaterHabitId,date,storedWater);}
            if(storedSteps==0&&oldSteps>0){storedSteps=oldSteps;db.saveDailyHabitValue(coreWalkingHabitId,date,storedSteps);}
            if(storedReading==0&&oldReading>0){storedReading=oldReading;db.saveDailyHabitValue(coreReadingHabitId,date,storedReading);}
            waterMl=(int)Math.round(storedWater);walkingSteps=(int)Math.round(storedSteps);readingAccumulatedMillis=(long)storedReading;
            db.close();
        }else{waterMl=p.getInt(date+"_water",0);walkingSteps=p.getInt(date+"_steps",0);readingAccumulatedMillis=p.getLong(date+"_reading_ms",0);}
        readingMinutes=(int)(readingAccumulatedMillis/60_000L);remainingMillis=Math.max(0,readingGoal*60_000L-readingAccumulatedMillis);
    }
    private void saveTodayProgress(){String date=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date());getSharedPreferences("habit_daily_progress",MODE_PRIVATE).edit().putInt(date+"_water",waterMl).putInt(date+"_steps",walkingSteps).putLong(date+"_reading_ms",readingAccumulatedMillis).apply();if(sessionUserId!=null&&coreWaterHabitId!=null){DatabaseHelper db=new DatabaseHelper(this);db.saveDailyHabitValue(coreWaterHabitId,date,waterMl);db.saveDailyHabitValue(coreWalkingHabitId,date,walkingSteps);db.saveDailyHabitValue(coreReadingHabitId,date,readingAccumulatedMillis);db.close();}}
    private String formatDuration(long millis){return String.format(Locale.getDefault(),"%02d:%02d",millis/60_000L,(millis/1000L)%60L);}

    private void setCheckedSafe(CheckBox cb, boolean checked) {
        if (cb != null) cb.setChecked(checked);
    }

    private void setupMoodListeners() {
        View history=findViewById(R.id.btnMoodHistory);if(history!=null)history.setOnClickListener(v->startActivity(new Intent(this,MoodHistoryActivity.class)));
        bindMood(R.id.moodVerySad, "Rất buồn", "very_sad");
        bindMood(R.id.moodSad, "Buồn", "sad");
        bindMood(R.id.moodNormal, "Bình thường", "normal");
        bindMood(R.id.moodHappy, "Vui", "happy");
        bindMood(R.id.moodGreat, "Tuyệt vời", "great");
    }

    private void bindMood(int viewId, String label, String code) {
        View view = findViewById(viewId);
        if (view != null && tvMoodStatus != null) {
            view.setOnClickListener(v -> {tvMoodStatus.setText(label);String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date());getSharedPreferences("habit_moods",MODE_PRIVATE).edit().putString(day,code).apply();renderMoodHistory();});
        }
    }

    private void renderMoodHistory(){int[] ids={R.id.moodDay1,R.id.moodDay2,R.id.moodDay3,R.id.moodDay4,R.id.moodDay5,R.id.moodDay6,R.id.moodDay7};String[] codes={"very_sad","sad","normal","happy","great"};int[] icons={R.drawable.ic_mood_very_sad,R.drawable.ic_mood_sad,R.drawable.ic_mood_normal,R.drawable.ic_mood_happy,R.drawable.ic_mood_great};String[] labels={"Rất buồn","Buồn","Bình thường","Vui","Tuyệt vời"};android.content.SharedPreferences prefs=getSharedPreferences("habit_moods",MODE_PRIVATE);Calendar day=Calendar.getInstance();day.add(Calendar.DAY_OF_MONTH,-6);for(int i=0;i<7;i++){TextView item=findViewById(ids[i]);String date=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(day.getTime());String code=prefs.getString(date,null);int icon=R.drawable.ic_mood_normal;for(int j=0;j<codes.length;j++)if(codes[j].equals(code))icon=icons[j];item.setText(new SimpleDateFormat("dd",Locale.getDefault()).format(day.getTime()));android.graphics.drawable.Drawable d=getDrawable(icon);if(d!=null){int size=dpToPx(25);d.setBounds(0,0,size,size);item.setCompoundDrawables(null,d,null,null);item.setCompoundDrawablePadding(dpToPx(3));}if(i==6&&tvMoodStatus!=null){String current=prefs.getString(date,null);String label="Chưa ghi";for(int j=0;j<codes.length;j++)if(codes[j].equals(current))label=labels[j];tvMoodStatus.setText(label);}day.add(Calendar.DAY_OF_MONTH,1);}}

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








