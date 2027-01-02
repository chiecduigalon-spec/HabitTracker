package vn.edu.hau.habit;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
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

        // Nút "Tiếp tục" và phím Back đều về màn chính (Home)
        findViewById(R.id.btnContinue).setOnClickListener(v -> goHome());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goHome();
            }
        });
    }

    /** Về màn chính: dùng lại màn chính đang có trong ngăn xếp, chưa có thì mở mới. */
    private void goHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}