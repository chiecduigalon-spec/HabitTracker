package vn.edu.hau.appsk

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dki)

        val tilUsername = findViewById<TextInputLayout>(R.id.tilUsername)
        val tilEmail = findViewById<TextInputLayout>(R.id.tilEmail)
        val tilPassword = findViewById<TextInputLayout>(R.id.tilPassword)
        val tilConfirm = findViewById<TextInputLayout>(R.id.tilConfirmPassword)

        val etUsername = findViewById<TextInputEditText>(R.id.etUsername)
        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val etConfirm = findViewById<TextInputEditText>(R.id.etConfirmPassword)

        val btnRegister = findViewById<MaterialButton>(R.id.btnRegister)
        val tvLogin = findViewById<TextView>(R.id.tvLogin)

        etUsername.addTextChangedListener(clearErrorWatcher(tilUsername))
        etEmail.addTextChangedListener(clearErrorWatcher(tilEmail))
        etPassword.addTextChangedListener(clearErrorWatcher(tilPassword))
        etConfirm.addTextChangedListener(clearErrorWatcher(tilConfirm))

        btnRegister.setOnClickListener {
            val account = etEmail.text?.toString()?.trim().orEmpty()
            val password = etPassword.text?.toString().orEmpty()
            val confirm = etConfirm.text?.toString().orEmpty()

            var ok = true
            if (account.isEmpty()) {
                tilEmail.error = "Nhập Email hoặc Số điện thoại"
                ok = false
            } else if (!isValidEmailOrPhone(account)) {
                tilEmail.error = "Email hoặc Số điện thoại chưa đúng định dạng"
                ok = false
            } else {
                tilEmail.error = null
            }

            if (password.length < 6) {
                tilPassword.error = "Mật khẩu tối thiểu 6 ký tự"
                ok = false
            } else {
                tilPassword.error = null
            }

            if (confirm != password) {
                tilConfirm.error = "Mật khẩu nhập lại chưa khớp"
                ok = false
            } else {
                tilConfirm.error = null
            }

            if (!ok) return@setOnClickListener

            if (!AuthStore.register(this, account, password)) {
                tilEmail.error = "Tài khoản này đã tồn tại"
                return@setOnClickListener
            }

            Toast.makeText(this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, LoginActivity::class.java).apply {
                putExtra("PREFILL_ACCOUNT", account)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
            MainActivity.applyFadeTransition(this)
            finish()
        }

        tvLogin.setOnClickListener {
            finish()
            MainActivity.applyFadeTransition(this)
        }
    }

    private fun isValidEmailOrPhone(value: String): Boolean {
        val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        val phoneRegex = Regex("^0[0-9]{9}$")
        return emailRegex.matches(value) || phoneRegex.matches(value)
    }

    private fun clearErrorWatcher(layout: TextInputLayout): TextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            if (layout.error != null) layout.error = null
        }
        override fun afterTextChanged(s: Editable?) = Unit
    }
}