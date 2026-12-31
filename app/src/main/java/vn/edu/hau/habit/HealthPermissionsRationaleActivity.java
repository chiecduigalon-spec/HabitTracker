package vn.edu.hau.habit;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class HealthPermissionsRationaleActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView message = new TextView(this);
        message.setText("KaPiPii chỉ đọc tổng số bước trong ngày từ Health Connect để cập nhật tiến độ đi bộ. Ứng dụng không ghi hoặc chia sẻ dữ liệu sức khỏe này.");
        message.setTextSize(18);
        message.setPadding(48, 48, 48, 48);
        message.setGravity(Gravity.CENTER_VERTICAL);
        setContentView(message);
    }
}
