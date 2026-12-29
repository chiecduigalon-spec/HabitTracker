package vn.edu.hau.habit;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class JournalActivity extends AppCompatActivity {
    private final int[] moodIds = new int[]{
            R.id.moodVerySad,
            R.id.moodSad,
            R.id.moodNormal,
            R.id.moodHappy,
            R.id.moodGreat
    };
    private int selectedMood = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_journal);

        TextView date = findViewById(R.id.tvJournalDate);
        if (date != null) {
            Locale vietnamese = new Locale("vi", "VN");
            date.setText(new SimpleDateFormat("EEEE, dd 'tháng' MM", vietnamese)
                    .format(new Date()).toUpperCase(vietnamese));
        }

        ImageButton back = findViewById(R.id.btnJournalBack);
        if (back != null) back.setOnClickListener(v -> finish());

        for (int i = 0; i < moodIds.length; i++) {
            final int index = i;
            View mood = findViewById(moodIds[i]);
            if (mood != null) mood.setOnClickListener(v -> selectMood(index));
        }

        View saveButton = findViewById(R.id.btnSaveJournal);
        if (saveButton != null) saveButton.setOnClickListener(v -> {
            EditText title = findViewById(R.id.etJournalTitle);
            EditText body = findViewById(R.id.etJournalBody);
            String titleText = title == null ? "" : title.getText().toString().trim();
            String bodyText = body == null ? "" : body.getText().toString().trim();
            if (titleText.isEmpty() && bodyText.isEmpty()) {
                Toast.makeText(this, "Hãy viết vài dòng cho nhật ký nhé", Toast.LENGTH_SHORT).show();
                return;
            }
            String userId=getSharedPreferences("auth_session",MODE_PRIVATE).getString("user_id",null);
            if(userId==null){Toast.makeText(this,"Phiên đăng nhập đã hết. Hãy đăng nhập lại.",Toast.LENGTH_LONG).show();return;}
            String entryDate=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());
            DatabaseHelper db=new DatabaseHelper(this);
            try{
                db.insertJournal(userId,titleText.isEmpty()?"Nhật ký hôm nay":titleText,bodyText,entryDate);
                if(selectedMood>=0){String[] codes={"very_sad","sad","normal","happy","great"};db.insertMood(userId,codes[selectedMood],selectedMood+1,"");getSharedPreferences("habit_moods",MODE_PRIVATE).edit().putString(entryDate,codes[selectedMood]).apply();}
                Toast.makeText(this,"Đã lưu nhật ký",Toast.LENGTH_SHORT).show();finish();
            }catch(Exception e){Toast.makeText(this,"Lưu nhật ký chưa thành công. Vui lòng thử lại.",Toast.LENGTH_LONG).show();}
            finally{db.close();}
        });
    }

    private void selectMood(int index) {
        if (selectedMood >= 0) {
            View previous = findViewById(moodIds[selectedMood]);
            if (previous != null) previous.setBackgroundResource(R.drawable.bg_soft_card);
        }
        selectedMood = index;
        View selected = findViewById(moodIds[index]);
        if (selected != null) selected.setBackgroundResource(R.drawable.bg_pill_white);
    }
}
