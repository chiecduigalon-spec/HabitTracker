package vn.edu.hau.appsk

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class IntroActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.gioithieu)

        findViewById<MaterialButton>(R.id.btnContinue)?.setOnClickListener {
            startActivity(Intent(this, GoalActivity::class.java))
            MainActivity.applyFadeTransition(this)
        }

        findViewById<MaterialButton>(R.id.btnSkip)?.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            MainActivity.applyFadeTransition(this)
            finish()
        }
    }
}