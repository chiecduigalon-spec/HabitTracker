package vn.edu.hau.habit;

import android.os.Bundle;
import android.content.Intent;
import androidx.appcompat.app.AppCompatActivity;

public class ModauActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean signedIn = getSharedPreferences("auth_session", MODE_PRIVATE)
                .getBoolean("signed_in", false);
        if (signedIn) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.modau);

        NavHelper.bind(this, R.id.main_modau, GioithieuActivity.class, false);
    }
}
