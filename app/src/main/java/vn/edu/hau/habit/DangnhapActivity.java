package vn.edu.hau.habit;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DangnhapActivity extends AppCompatActivity {
    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    private EditText etEmail, etPassword;
    private TextInputLayout tilEmail, tilPassword;
    private MaterialButton btnLogin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dangnhap);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        btnLogin = findViewById(R.id.btnLogin);

        btnLogin.setOnClickListener(v -> login());
        NavHelper.bind(this, R.id.tvRegister, DangkiActivity.class, false);

        findViewById(R.id.tvForgotPassword).setOnClickListener(v ->
                Toast.makeText(this, "Đặt lại mật khẩu cần dịch vụ xác minh email; hiện chưa tích hợp.",
                        Toast.LENGTH_LONG).show());
        findViewById(R.id.btnLoginFacebook).setOnClickListener(v -> showProviderNotReady());
        findViewById(R.id.btnLoginGoogle).setOnClickListener(v -> showProviderNotReady());
        findViewById(R.id.btnLoginPhone).setOnClickListener(v -> showProviderNotReady());
    }

    private void login() {
        tilEmail.setError(null);
        tilPassword.setError(null);
        String identifier = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
        String passwordText = etPassword.getText() == null ? "" : etPassword.getText().toString();

        boolean looksLikeEmail = Patterns.EMAIL_ADDRESS.matcher(identifier).matches();
        String normalizedPhone = DatabaseHelper.normalizePhone(identifier);
        boolean looksLikePhone = normalizedPhone.matches("\\+?[0-9]{8,15}");
        if (!looksLikeEmail && !looksLikePhone) {
            tilEmail.setError("Nhập email hoặc số điện thoại hợp lệ");
            etEmail.requestFocus();
            return;
        }
        if (passwordText.isEmpty()) {
            tilPassword.setError("Nhập mật khẩu");
            etPassword.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        char[] password = passwordText.toCharArray();
        etPassword.setText("");
        dbExecutor.execute(() -> {
            DatabaseHelper.AuthResult result;
            DatabaseHelper database = new DatabaseHelper(getApplicationContext());
            try {
                result = database.authenticate(identifier, password);
            } finally {
                java.util.Arrays.fill(password, '\0');
                database.close();
            }
            runOnUiThread(() -> {
                if (isFinishing()) return;
                btnLogin.setEnabled(true);
                if (result.code == DatabaseHelper.AUTH_SUCCESS) {
                    DatabaseHelper.saveSession(this, result);
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                } else if (result.code == DatabaseHelper.AUTH_INVALID_CREDENTIALS) {
                    tilPassword.setError("Email/số điện thoại hoặc mật khẩu chưa đúng");
                } else {
                    Toast.makeText(this, "Chưa thể truy cập dữ liệu tài khoản. Thử lại nhé.",
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void showProviderNotReady() {
        Toast.makeText(this, "Đăng nhập qua dịch vụ này chưa được tích hợp.", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        dbExecutor.shutdown();
        super.onDestroy();
    }
}
