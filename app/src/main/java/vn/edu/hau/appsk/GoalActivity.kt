package vn.edu.hau.appsk

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class GoalActivity : AppCompatActivity() {

    private var selectedGoal: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.muctieu)

        val btnGoal1 = findViewById<MaterialButton>(R.id.btnGoal1)
        val btnGoal2 = findViewById<MaterialButton>(R.id.btnGoal2)
        val btnGoal3 = findViewById<MaterialButton>(R.id.btnGoal3)
        val btnGoal4 = findViewById<MaterialButton>(R.id.btnGoal4)
        val btnContinue = findViewById<MaterialButton>(R.id.btnContinue)
        val btnSkip = findViewById<MaterialButton>(R.id.btnSkip)

        val goalButtons = listOf(btnGoal1, btnGoal2, btnGoal3, btnGoal4)

        val defaultBg = ColorStateList.valueOf(Color.parseColor("#FFFFFF"))
        val selectedBg = ColorStateList.valueOf(Color.parseColor("#EEF4DF"))
        val defaultStroke = ColorStateList.valueOf(Color.parseColor("#CFE0B4"))
        val selectedStroke = ColorStateList.valueOf(Color.parseColor("#4B6B2B"))
        val defaultText = Color.parseColor("#1A2613")
        val selectedText = Color.parseColor("#2E4718")

        fun updateSelection(chosen: MaterialButton) {
            goalButtons.forEach { button ->
                val isChosen = button.id == chosen.id
                button.isSelected = isChosen
                button.backgroundTintList = if (isChosen) selectedBg else defaultBg
                button.strokeColor = if (isChosen) selectedStroke else defaultStroke
                button.strokeWidth = if (isChosen) 6 else 4 // px ~ 2dp / 1.5dp tùy mật độ
                button.setTextColor(if (isChosen) selectedText else defaultText)
            }
            selectedGoal = chosen.text.toString().trim()
        }

        goalButtons.forEach { button ->
            button.setOnClickListener { updateSelection(button) }
        }

        btnContinue.setOnClickListener {
            val goal = selectedGoal
            if (goal == null) {
                Toast.makeText(this, "Bạn chọn 1 mục tiêu trước nhé!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val intent = Intent(this, PaceActivity::class.java).apply {
                putExtra("EXTRA_GOAL", goal)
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