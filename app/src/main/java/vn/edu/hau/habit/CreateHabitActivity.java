package vn.edu.hau.habit;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class CreateHabitActivity extends AppCompatActivity {
    private EditText title,goal;private Spinner category,goalType;private CheckBox[] days=new CheckBox[7];private Switch reminder;private TextView reminderTime;private int hour=7,minute=0;
    private final String[] dayLabels={"T2","T3","T4","T5","T6","T7","CN"};

    @Override protected void onCreate(Bundle state){super.onCreate(state);setContentView(R.layout.activity_create_habit);title=findViewById(R.id.etHabitTitle);goal=findViewById(R.id.etHabitGoal);category=findViewById(R.id.spHabitCategory);goalType=findViewById(R.id.spHabitGoalType);reminder=findViewById(R.id.swHabitReminder);reminderTime=findViewById(R.id.btnHabitReminderTime);
        ArrayAdapter<String> categories=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"🌿  Tinh thần","💧  Sức khỏe","📚  Học tập","✨  Khác"});categories.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);category.setAdapter(categories);
        ArrayAdapter<String> units=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Phút","Lần","ml","Bước"});units.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);goalType.setAdapter(units);goal.setText("5");
        int[] ids={R.id.dayMon,R.id.dayTue,R.id.dayWed,R.id.dayThu,R.id.dayFri,R.id.daySat,R.id.daySun};for(int i=0;i<ids.length;i++)days[i]=findViewById(ids[i]);
        findViewById(R.id.btnCreateHabitBack).setOnClickListener(v->finish());reminderTime.setOnClickListener(v->new TimePickerDialog(this,(picker,h,m)->{hour=h;minute=m;reminderTime.setText(String.format(Locale.getDefault(),"◷  Nhắc nhở                         %02d:%02d  ⌄",h,m));},hour,minute,true).show());findViewById(R.id.btnSaveHabit).setOnClickListener(v->saveHabit());
    }

    private void saveHabit(){String name=title.getText().toString().trim();if(name.isEmpty()){title.setError("Nhập tên thói quen");return;}double amount;try{amount=Double.parseDouble(goal.getText().toString().trim());if(amount<=0)throw new NumberFormatException();}catch(Exception e){goal.setError("Nhập mục tiêu lớn hơn 0");return;}
        String user=getSharedPreferences("auth_session",MODE_PRIVATE).getString("user_id",null);if(user==null){Toast.makeText(this,"Bạn cần đăng nhập lại",Toast.LENGTH_SHORT).show();finish();return;}
        int mask=0;for(int i=0;i<7;i++)if(days[i].isChecked())mask|=1<<i;if(mask==0){Toast.makeText(this,"Chọn ít nhất một ngày lặp",Toast.LENGTH_SHORT).show();return;}
        String[] units={"phút","lần","ml","bước"};String unit=units[goalType.getSelectedItemPosition()];String type=goalType.getSelectedItemPosition()==0?"duration":"quantity";String[] categories={"Tinh thần","Sức khỏe","Học tập","Khác"};String cat=categories[category.getSelectedItemPosition()];String date=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new java.util.Date());DatabaseHelper db=new DatabaseHelper(this);String id=db.insertHabit(user,name,cat,type,amount,unit,date,"weekly",mask);
        if(reminder.isChecked()){int notificationId=id.hashCode()&0x7fffffff;db.saveReminder(id,String.format(Locale.US,"%02d:%02d",hour,minute),mask,notificationId);if(Build.VERSION.SDK_INT<33||checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)schedule(id,name,mask,notificationId);else Toast.makeText(this,"Thói quen đã lưu. Cho phép thông báo để bật nhắc nhở.",Toast.LENGTH_LONG).show();}
        db.close();Toast.makeText(this,"Đã tạo thói quen",Toast.LENGTH_SHORT).show();finish();
    }

    private void schedule(String id,String name,int mask,int notificationId){Calendar first=Calendar.getInstance();first.set(Calendar.HOUR_OF_DAY,hour);first.set(Calendar.MINUTE,minute);first.set(Calendar.SECOND,0);if(first.getTimeInMillis()<=System.currentTimeMillis())first.add(Calendar.DAY_OF_MONTH,1);Intent intent=new Intent(this,HabitReminderReceiver.class).putExtra("title",name).putExtra("mask",mask).putExtra("id",notificationId);PendingIntent pi=PendingIntent.getBroadcast(this,notificationId,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);((AlarmManager)getSystemService(ALARM_SERVICE)).setInexactRepeating(AlarmManager.RTC_WAKEUP,first.getTimeInMillis(),AlarmManager.INTERVAL_DAY,pi);}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}
