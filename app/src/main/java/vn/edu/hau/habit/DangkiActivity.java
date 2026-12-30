package vn.edu.hau.habit;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DangkiActivity extends AppCompatActivity {
    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    private EditText etUsername, etEmail, etPhone, etPassword, etConfirmPassword;
    private TextInputLayout tilUsername, tilEmail, tilPhone, tilPassword, tilConfirmPassword;
    private MaterialButton btnRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dki);

        etUsername = findViewById(R.id.etUsername);
        etEmail = findViewById(R.id.etEmail);
        etPhone = findViewById(R.id.etPhone);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        tilUsername = findViewById(R.id.tilUsername);
        tilEmail = findViewById(R.id.tilEmail);
        tilPhone = findViewById(R.id.tilPhone);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);
        btnRegister = findViewById(R.id.btnRegister);

        btnRegister.setOnClickListener(v -> register());
        NavHelper.bind(this, R.id.tvLogin, DangnhapActivity.class, false);
    }

    private void register() {
        clearErrors();
        String username = textOf(etUsername).trim();
        String email = textOf(etEmail).trim();
        String phone = DatabaseHelper.normalizePhone(textOf(etPhone));
        String passwordText = textOf(etPassword);
        String confirmation = textOf(etConfirmPassword);

        if (username.isEmpty()) {
            tilUsername.setError("Nhập tên hiển thị");
            etUsername.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Nhập email hợp lệ");
            etEmail.requestFocus();
            return;
        }
        if (!phone.isEmpty() && !phone.matches("\\+?[0-9]{8,15}")) {
            tilPhone.setError("Số điện thoại gồm 8–15 chữ số");
            etPhone.requestFocus();
            return;
        }
        if (passwordText.length() < 8) {
            tilPassword.setError("Mật khẩu cần ít nhất 8 ký tự");
            etPassword.requestFocus();
            return;
        }
        if (!passwordText.equals(confirmation)) {
            tilConfirmPassword.setError("Mật khẩu nhập lại chưa khớp");
            etConfirmPassword.requestFocus();
            return;
        }

        btnRegister.setEnabled(false);
        char[] password = passwordText.toCharArray();
        etPassword.setText("");
        etConfirmPassword.setText("");
        dbExecutor.execute(() -> {
            DatabaseHelper.AuthResult result;
            DatabaseHelper database = new DatabaseHelper(getApplicationContext());
            try {
                result = database.registerAccount(username, email, phone, password);
            } finally {
                Arrays.fill(password, '\0');
                database.close();
            }
            runOnUiThread(() -> {
                if (isFinishing()) return;
                btnRegister.setEnabled(true);
                if (result.code == DatabaseHelper.AUTH_SUCCESS) {
                    DatabaseHelper.saveSession(this, result);
                    Toast.makeText(this, "Tạo tài khoản thành công", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                } else if (result.code == DatabaseHelper.AUTH_EMAIL_EXISTS) {
                    tilEmail.setError("Email hoặc số điện thoại đã được đăng ký");
                    etEmail.requestFocus();
                } else {
                    Toast.makeText(this, "Chưa thể tạo tài khoản. Thử lại nhé.",
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void clearErrors() {
        tilUsername.setError(null);
        tilEmail.setError(null);
        tilPhone.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
    }

    private String textOf(EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    @Override
    protected void onDestroy() {
        dbExecutor.shutdown();
        super.onDestroy();
    }
}
