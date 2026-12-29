package vn.edu.hau.habit;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class MoodHistoryActivity extends AppCompatActivity {
    private final Calendar month=Calendar.getInstance();
    private GridLayout grid;
    private TextView yearLabel,monthLabel;
    private final String[] codes={"very_sad","sad","normal","happy","great"};
    private final String[] names={"Rất buồn","Buồn","Bình thường","Vui","Tuyệt vời"};
    private final int[] icons={R.drawable.ic_mood_very_sad,R.drawable.ic_mood_sad,R.drawable.ic_mood_normal,R.drawable.ic_mood_happy,R.drawable.ic_mood_great};

    @Override protected void onCreate(Bundle state){super.onCreate(state);setContentView(R.layout.activity_mood_history);grid=findViewById(R.id.moodCalendarGrid);yearLabel=findViewById(R.id.tvMoodHistoryYear);monthLabel=findViewById(R.id.tvMoodHistoryMonth);findViewById(R.id.btnMoodHistoryBack).setOnClickListener(v->finish());findViewById(R.id.btnMoodPrevious).setOnClickListener(v->{month.add(Calendar.MONTH,-1);render();});findViewById(R.id.btnMoodNext).setOnClickListener(v->{month.add(Calendar.MONTH,1);render();});render();}

    private void render(){yearLabel.setText(String.valueOf(month.get(Calendar.YEAR)));monthLabel.setText(new SimpleDateFormat("MMMM",new Locale("vi","VN")).format(month.getTime()));
        LinearLayout weekdays=findViewById(R.id.moodCalendarWeekdays);weekdays.removeAllViews();String[] labels={"T2","T3","T4","T5","T6","T7","CN"};for(String label:labels){TextView t=new TextView(this);t.setText(label);t.setGravity(Gravity.CENTER);t.setTextColor(0xff71815f);t.setTextSize(11);weekdays.addView(t,new LinearLayout.LayoutParams(0,dp(36),1));}
        grid.removeAllViews();grid.setColumnCount(7);Calendar first=(Calendar)month.clone();first.set(Calendar.DAY_OF_MONTH,1);int offset=(first.get(Calendar.DAY_OF_WEEK)+5)%7;int days=first.getActualMaximum(Calendar.DAY_OF_MONTH);int cellWidth=getResources().getDisplayMetrics().widthPixels-dp(40);cellWidth/=7;
        for(int i=0;i<42;i++){final int dayNum=i-offset+1;LinearLayout cell=new LinearLayout(this);cell.setGravity(Gravity.CENTER);cell.setOrientation(LinearLayout.VERTICAL);GridLayout.LayoutParams lp=new GridLayout.LayoutParams(GridLayout.spec(i/7),GridLayout.spec(i%7));lp.width=cellWidth;lp.height=dp(75);cell.setLayoutParams(lp);
            if(dayNum<1||dayNum>days){grid.addView(cell);continue;}Calendar date=(Calendar)first.clone();date.set(Calendar.DAY_OF_MONTH,dayNum);String key=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(date.getTime());String code=getSharedPreferences("habit_moods",MODE_PRIVATE).getString(key,null);
            if(code!=null){ImageView icon=new ImageView(this);icon.setImageResource(iconFor(code));icon.setContentDescription(nameFor(code));icon.setScaleType(ImageView.ScaleType.FIT_CENTER);cell.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));TextView number=new TextView(this);number.setText(String.valueOf(dayNum));number.setTextColor(0xff34472a);number.setTextSize(11);cell.addView(number);cell.setOnClickListener(v->Toast.makeText(this,nameFor(code)+" • "+key,Toast.LENGTH_SHORT).show());}
            else{TextView number=new TextView(this);number.setText(String.valueOf(dayNum));number.setGravity(Gravity.CENTER);number.setTextColor(0xff74806b);number.setTextSize(14);number.setBackgroundResource(R.drawable.bg_soft_card);LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(dp(42),dp(42));cell.addView(number,nlp);}
            grid.addView(cell);
        }
    }
    private int iconFor(String code){for(int i=0;i<codes.length;i++)if(codes[i].equals(code))return icons[i];return icons[2];}
    private String nameFor(String code){for(int i=0;i<codes.length;i++)if(codes[i].equals(code))return names[i];return "Tâm trạng";}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}
