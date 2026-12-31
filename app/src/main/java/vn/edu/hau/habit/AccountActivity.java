package vn.edu.hau.habit;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import java.util.List;
import java.util.TimeZone;

public class AccountActivity extends AppCompatActivity {
    private DatabaseHelper database;
    private String userId;
    private DatabaseHelper.UserProfileRow profile;
    private android.content.SharedPreferences settings() { return getSharedPreferences("account_settings", MODE_PRIVATE); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.caidat);
        userId=getSharedPreferences("auth_session",MODE_PRIVATE).getString("user_id",null);
        if(userId==null){logout();return;}
        database=new DatabaseHelper(this);bindActions();renderAccount();
    }
    @Override protected void onResume(){super.onResume();if(database!=null&&userId!=null)renderAccount();}

    private void bindActions(){
        findViewById(R.id.cardProfile).setOnClickListener(v->editProfile());
        findViewById(R.id.rowLogout).setOnClickListener(v->confirmLogout());
        findViewById(R.id.rowTimezone).setOnClickListener(v->chooseTimezone());
        findViewById(R.id.rowArchivedHabits).setOnClickListener(v->showArchivedHabits());
        findViewById(R.id.rowAiPolicy).setOnClickListener(v->showAiPolicy());
        findViewById(R.id.rowChangePassword).setOnClickListener(v->changePasswordDialog());
        findViewById(R.id.rowDeleteAccount).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Xóa tài khoản").setMessage("Xóa tài khoản sẽ xóa vĩnh viễn dữ liệu cá nhân, thói quen, nhật ký và cảm xúc trên thiết bị. Chức năng này chưa được bật để tránh xóa nhầm dữ liệu.").setPositiveButton("Đóng",null).show());
        SwitchCompat reminders=findViewById(R.id.swReminder);reminders.setChecked(settings().getBoolean("reminders_enabled_"+userId,true));
        reminders.setOnCheckedChangeListener((button,checked)->{settings().edit().putBoolean("reminders_enabled_"+userId,checked).apply();Toast.makeText(this,checked?"Đã bật nhắc nhở":"Đã tắt nhắc nhở",Toast.LENGTH_SHORT).show();});
        SwitchCompat history=findViewById(R.id.swChatHistory);history.setChecked(settings().getBoolean("chat_history_"+userId,true));
        history.setOnCheckedChangeListener((button,checked)->{settings().edit().putBoolean("chat_history_"+userId,checked).apply();Toast.makeText(this,checked?"Chat mới sẽ được lưu lịch sử":"Chat mới sẽ không được lưu lịch sử",Toast.LENGTH_SHORT).show();});
    }

    private void renderAccount(){
        profile=database.getUserProfile(userId);if(profile==null){logout();return;}
        ((TextView)findViewById(R.id.tvName)).setText(value(profile.displayName,"Người dùng"));
        ((TextView)findViewById(R.id.tvEmail)).setText(value(profile.email,"Chưa có email"));
        int[] stats=database.getAccountHabitStats(userId);
        ((TextView)findViewById(R.id.tvCurrentStreak)).setText(String.valueOf(stats[0]));
        ((TextView)findViewById(R.id.tvBestStreak)).setText(String.valueOf(stats[1]));
        ((TextView)findViewById(R.id.tvCompletionRate)).setText(stats[2]+"%");
        setRowLabel(R.id.rowTimezone,"Múi giờ ("+value(profile.timezone,TimeZone.getDefault().getID())+")");
        setRowLabel(R.id.rowArchivedHabits,"Thói quen lưu trữ ("+database.getArchivedHabits(userId).size()+")");
    }
    private void setRowLabel(int id,String label){LinearLayout row=findViewById(id);for(int i=0;i<row.getChildCount();i++)if(row.getChildAt(i) instanceof TextView){((TextView)row.getChildAt(i)).setText(label);return;}}

    private void editProfile(){
        LinearLayout box=form();EditText name=field("Tên hiển thị",profile.displayName,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);EditText phone=field("Số điện thoại",profile.phone,InputType.TYPE_CLASS_PHONE);box.addView(name);box.addView(phone);
        new AlertDialog.Builder(this).setTitle("Thông tin tài khoản").setView(box).setNegativeButton("Hủy",null).setPositiveButton("Lưu",(d,w)->{String n=name.getText().toString().trim();if(n.isEmpty()){toast("Tên không được để trống");return;}if(database.updateUserProfile(userId,n,phone.getText().toString(),profile.timezone)){getSharedPreferences("auth_session",MODE_PRIVATE).edit().putString("display_name",n).apply();renderAccount();toast("Đã cập nhật hồ sơ");}else toast("Không cập nhật được hồ sơ");}).show();
    }
    private void chooseTimezone(){String[] ids=TimeZone.getAvailableIDs();String current=value(profile.timezone,TimeZone.getDefault().getID());int selected=0;for(int i=0;i<ids.length;i++)if(ids[i].equals(current)){selected=i;break;}new AlertDialog.Builder(this).setTitle("Chọn múi giờ").setSingleChoiceItems(ids,selected,(d,i)->{database.updateUserProfile(userId,profile.displayName,profile.phone,ids[i]);renderAccount();d.dismiss();toast("Đã lưu múi giờ");}).setNegativeButton("Hủy",null).show();}
    private void showArchivedHabits(){List<DatabaseHelper.HabitRow> rows=database.getArchivedHabits(userId);if(rows.isEmpty()){new AlertDialog.Builder(this).setTitle("Thói quen lưu trữ").setMessage("Bạn chưa có thói quen nào được lưu trữ.").setPositiveButton("Đóng",null).show();return;}String[] names=new String[rows.size()];for(int i=0;i<rows.size();i++)names[i]=rows.get(i).title;new AlertDialog.Builder(this).setTitle("Chọn thói quen để khôi phục").setItems(names,(d,i)->new AlertDialog.Builder(this).setTitle("Khôi phục thói quen?").setMessage(rows.get(i).title).setNegativeButton("Hủy",null).setPositiveButton("Khôi phục",(x,y)->{database.setHabitStatus(userId,rows.get(i).id,"active");renderAccount();toast("Đã khôi phục thói quen");}).show()).setNegativeButton("Đóng",null).show();}
    private void showAiPolicy(){new AlertDialog.Builder(this).setTitle("Giới hạn & chính sách AI").setMessage("AI chỉ hỗ trợ lập kế hoạch thói quen và gợi ý tự chăm sóc; không chẩn đoán hoặc điều trị. Nội dung chat được gửi tới Gemini để tạo phản hồi, vì vậy tránh nhập thông tin nhạy cảm. Tắt Lưu lịch sử chat để tin nhắn mới không lưu trong cơ sở dữ liệu ứng dụng.").setPositiveButton("Đã hiểu",null).show();}
    private void changePasswordDialog(){LinearLayout box=form();EditText old=field("Mật khẩu hiện tại","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD),next=field("Mật khẩu mới (ít nhất 6 ký tự)","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD),again=field("Nhập lại mật khẩu mới","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);box.addView(old);box.addView(next);box.addView(again);new AlertDialog.Builder(this).setTitle("Đổi mật khẩu").setView(box).setNegativeButton("Hủy",null).setPositiveButton("Cập nhật",(d,w)->{String a=next.getText().toString();if(a.length()<6){toast("Mật khẩu mới cần ít nhất 6 ký tự");return;}if(!a.equals(again.getText().toString())){toast("Mật khẩu nhập lại chưa khớp");return;}toast(database.changePassword(userId,old.getText().toString().toCharArray(),a.toCharArray())?"Đã đổi mật khẩu":"Mật khẩu hiện tại không đúng");}).show();}

    private LinearLayout form(){LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(24,8,24,0);return box;}
    private EditText field(String hint,String text,int type){EditText e=new EditText(this);e.setHint(hint);e.setText(text==null?"":text);e.setInputType(type);return e;}
    private String value(String text,String fallback){return text==null||text.trim().isEmpty()?fallback:text;}
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    private void confirmLogout(){new AlertDialog.Builder(this).setTitle("Đăng xuất").setMessage("Bạn có muốn đăng xuất khỏi tài khoản này không?").setNegativeButton("Ở lại",null).setPositiveButton("Đăng xuất",(d,w)->logout()).show();}
    private void logout(){getSharedPreferences("auth_session",MODE_PRIVATE).edit().clear().apply();Intent i=new Intent(this,DangnhapActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(i);finish();}
    @Override protected void onDestroy(){if(database!=null)database.close();super.onDestroy();}
}
