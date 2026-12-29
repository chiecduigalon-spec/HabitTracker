package vn.edu.hau.habit;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainAiActivity  extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_ai_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, true);
        NavHelper.bind(this, R.id.navHabit, MainHabitActivity.class, true);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);

        NavHelper.bind(this,R.id.navAi, MainAiActivity.class, false );
        NavHelper.bind(this, R.id.navProfile, AccountActivity.class, false);
    }


}
