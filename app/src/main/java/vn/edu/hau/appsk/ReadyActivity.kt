package vn.edu.hau.appsk

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class ReadyActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.sansang)

        val goal = intent.getStringExtra("EXTRA_GOAL") ?: intent.getStringExtra("GOAL")
        val pace = intent.getStringExtra("EXTRA_PACE") ?: intent.getStringExtra("PACE")

        val btnContinue = findViewById<MaterialButton>(R.id.btnContinue)
        val btnSkip = findViewById<MaterialButton>(R.id.btnSkip)

        val goToAuth = {
            val intent = Intent(this, LoginActivity::class.java).apply {
                putExtra("EXTRA_GOAL", goal)
                putExtra("EXTRA_PACE", pace)
            }
            startActivity(intent)
            @Suppress("DEPRECATION")
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            finish()
        }

        btnContinue.setOnClickListener { goToAuth() }
        btnSkip.setOnClickListener { goToAuth() }
    }
}