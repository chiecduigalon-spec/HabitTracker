package com.example.streakapp;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.Calendar;


public class CongratulationActivity extends AppCompatActivity {

    public static final String EXTRA_DAY = "extra_day";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_congratulation);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootCongrats),
                (v, windowInsets) -> {
                    Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
                    v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return WindowInsetsCompat.CONSUMED;
                });

        int day = getIntent().getIntExtra(EXTRA_DAY, 1);
        ((TextView) findViewById(R.id.tvDay)).setText(getString(R.string.day_format, day));

        Calendar now = Calendar.getInstance();
        ((TextView) findViewById(R.id.tvDate)).setText(getString(R.string.congrats_date_format,
                now.get(Calendar.DAY_OF_MONTH),
                now.get(Calendar.MONTH) + 1,
                now.get(Calendar.YEAR)));

        findViewById(R.id.btnContinue).setOnClickListener(v -> finish());
    }
}