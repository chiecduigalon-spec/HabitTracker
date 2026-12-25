package vn.edu.hau.appsk

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class PaceActivity : AppCompatActivity() {

    private var selectedPace: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.nhipdo)

        val goal = intent.getStringExtra("EXTRA_GOAL") ?: intent.getStringExtra("GOAL")

        val btnTime1 = findViewById<MaterialButton>(R.id.btnTime1)
        val btnTime2 = findViewById<MaterialButton>(R.id.btnTime2)
        val btnTime3 = findViewById<MaterialButton>(R.id.btnTime3)
        val btnTime4 = findViewById<MaterialButton>(R.id.btnTime4)
        val btnContinue = findViewById<MaterialButton>(R.id.btnContinue)
        val btnSkip = findViewById<MaterialButton>(R.id.btnSkip)

        val timeButtons = listOf(btnTime1, btnTime2, btnTime3, btnTime4)

        val defaultBg = ColorStateList.valueOf(Color.parseColor("#FFFFFF"))
        val selectedBg = ColorStateList.valueOf(Color.parseColor("#EEF4DF"))
        val defaultStroke = ColorStateList.valueOf(Color.parseColor("#CFE0B4"))
        val selectedStroke = ColorStateList.valueOf(Color.parseColor("#4B6B2B"))
        val defaultText = Color.parseColor("#1A2613")
        val selectedText = Color.parseColor("#2E4718")

        fun updateSelection(chosen: MaterialButton) {
            timeButtons.forEach { button ->
                val isChosen = button.id == chosen.id
                button.isSelected = isChosen
                button.backgroundTintList = if (isChosen) selectedBg else defaultBg
                button.strokeColor = if (isChosen) selectedStroke else defaultStroke
                button.strokeWidth = if (isChosen) 6 else 4
                button.setTextColor(if (isChosen) selectedText else defaultText)
            }
            selectedPace = chosen.text.toString().trim()
        }

        timeButtons.forEach { button ->
            button.setOnClickListener { updateSelection(button) }
        }

        btnContinue.setOnClickListener {
            val pace = selectedPace
            if (pace == null) {
                Toast.makeText(this, "Bạn chọn 1 khung giờ trước nhé!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val intent = Intent(this, ReadyActivity::class.java).apply {
                putExtra("EXTRA_GOAL", goal)
                putExtra("EXTRA_PACE", pace)
            }
            startActivity(intent)
            @Suppress("DEPRECATION")
            overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right)
        }

        btnSkip.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}