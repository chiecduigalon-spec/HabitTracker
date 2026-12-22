package vn.edu.hau.habit;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class DangkiActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dki);

        NavHelper.bind(this, R.id.btnRegister, MainActivity.class, true);
        NavHelper.bind(this, R.id.tvLogin, DangnhapActivity.class, true);
    }
}