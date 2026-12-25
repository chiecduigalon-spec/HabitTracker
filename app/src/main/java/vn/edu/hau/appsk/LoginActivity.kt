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

class LoginActivity : AppCompatActivity() {

    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dangnhap)

        tilEmail = findViewById(R.id.tilEmail)
        tilPassword = findViewById(R.id.tilPassword)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)

        val btnLogin = findViewById<MaterialButton>(R.id.btnLogin)
        val tvForgotPassword = findViewById<TextView>(R.id.tvForgotPassword)
        val tvRegister = findViewById<TextView>(R.id.tvRegister)

        applyPrefillFromIntent(intent)

        etEmail.addTextChangedListener(clearErrorWatcher(tilEmail))
        etPassword.addTextChangedListener(clearErrorWatcher(tilPassword))

        btnLogin.setOnClickListener { attemptLogin() }

        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
            MainActivity.applyFadeTransition(this)
        }

        tvForgotPassword.setOnClickListener {
            val currentInput = etEmail.text?.toString()?.trim().orEmpty()
            val msg = if (currentInput.isNotEmpty()) {
                "Đã gửi hướng dẫn đặt lại mật khẩu tới $currentInput (bản thử nghiệm)."
            } else {
                "Nhập Email hoặc Số điện thoại trước rồi bấm Quên mật khẩu nhé."
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyPrefillFromIntent(intent)
    }

    private fun applyPrefillFromIntent(sourceIntent: Intent?) {
        val prefill = sourceIntent?.getStringExtra("PREFILL_ACCOUNT")?.trim().orEmpty()
        if (prefill.isNotEmpty()) {
            etEmail.setText(prefill)
            etPassword.text?.clear()
            tilEmail.error = null
            tilPassword.error = null
        }
    }

    private fun attemptLogin() {
        val account = etEmail.text?.toString()?.trim().orEmpty()
        val password = etPassword.text?.toString().orEmpty()

        var isValid = true

        if (account.isEmpty()) {
            tilEmail.error = "Vui lòng nhập Email hoặc Số điện thoại"
            isValid = false
        } else if (!isValidEmailOrPhone(account)) {
            tilEmail.error = "Email hoặc Số điện thoại chưa đúng định dạng"
            isValid = false
        } else {
            tilEmail.error = null
        }

        if (password.isEmpty()) {
            tilPassword.error = "Vui lòng nhập mật khẩu"
            isValid = false
        } else if (password.length < 6) {
            tilPassword.error = "Mật khẩu tối thiểu 6 ký tự"
            isValid = false
        } else {
            tilPassword.error = null
        }

        if (!isValid) return

        if (!AuthStore.login(this, account, password)) {
            tilPassword.error = "Sai tài khoản hoặc mật khẩu (hoặc chưa đăng ký)"
            return
        }

        onAuthSuccess(account.lowercase())
    }

    private fun onAuthSuccess(displayAccount: String) {
        val goal = intent.getStringExtra("EXTRA_GOAL")
        val pace = intent.getStringExtra("EXTRA_PACE")

        getSharedPreferences("kapipii_prefs", MODE_PRIVATE).edit().apply {
            putString("logged_in_account", displayAccount)
            if (!goal.isNullOrBlank()) putString("selected_goal", goal)
            if (!pace.isNullOrBlank()) putString("selected_pace", pace)
            apply()
        }

        Toast.makeText(this, "Đăng nhập thành công: $displayAccount", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, HomeActivity::class.java))
        MainActivity.applyFadeTransition(this)
        finishAffinity()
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