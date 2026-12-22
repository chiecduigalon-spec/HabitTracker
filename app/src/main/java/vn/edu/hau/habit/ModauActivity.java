package vn.edu.hau.habit;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class ModauActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.modau);

        NavHelper.bind(this, R.id.main_modau, SansangActivity.class, false);
    }
}