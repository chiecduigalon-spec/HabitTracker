package vn.edu.hau.appsk

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false

    private val goToIntro = Runnable {
        if (isFinishing || isDestroyed || navigated) return@Runnable
        navigated = true
        startActivity(Intent(this, IntroActivity::class.java))
        applyFadeTransition(this)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.modau)

        findViewById<View>(R.id.main)?.setOnClickListener {
            handler.removeCallbacks(goToIntro)
            goToIntro.run()
        }

        handler.postDelayed(goToIntro, 4000L)
    }

    override fun onDestroy() {
        handler.removeCallbacks(goToIntro)
        super.onDestroy()
    }

    companion object {
        fun applyFadeTransition(activity: Activity) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(
                    Activity.OVERRIDE_TRANSITION_OPEN,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
        }
    }
}