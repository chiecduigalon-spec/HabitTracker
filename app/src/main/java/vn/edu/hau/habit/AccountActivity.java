package vn.edu.hau.habit;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class AccountActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.caidat);

        renderAccount();
        findViewById(R.id.rowLogout).setOnClickListener(v -> confirmLogout());
    }

    private void renderAccount() {
        android.content.SharedPreferences session =
                getSharedPreferences("auth_session", MODE_PRIVATE);
        TextView name = findViewById(R.id.tvName);
        TextView email = findViewById(R.id.tvEmail);
        String displayName = session.getString("display_name", "Người dùng");
        String emailValue = session.getString("email", "");
        if (name != null) name.setText(displayName);
        if (email != null) email.setText(emailValue);
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Đăng xuất")
                .setMessage("Bạn có muốn đăng xuất khỏi tài khoản này không?")
                .setNegativeButton("Ở lại", null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> logout())
                .show();
    }

    private void logout() {
        getSharedPreferences("auth_session", MODE_PRIVATE)
                .edit()
                .clear()
                .apply();

        Intent intent = new Intent(this, DangnhapActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
