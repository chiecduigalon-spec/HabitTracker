package vn.edu.hau.habit;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class DangnhapActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dangnhap);

        // finishCurrent = true để bấm Back ở màn chính không quay lại màn đăng nhập
        NavHelper.bind(this, R.id.btnLogin, MainActivity.class, true);
        NavHelper.bind(this, R.id.tvRegister, DangkiActivity.class, false);
    }
}