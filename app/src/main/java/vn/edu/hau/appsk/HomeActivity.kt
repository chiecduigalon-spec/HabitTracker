package vn.edu.hau.appsk

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment

class HomeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        if (savedInstanceState == null) {
            openFragment(CaiDatFragment(), R.id.navSettings)
        }

        setupBottomNav()
    }

    private fun setupBottomNav() {
        val navCalendar = findViewById<View>(R.id.navCalendar)
        val navJournal = findViewById<View>(R.id.navJournal)
        val navCapybaraWrap = findViewById<View>(R.id.navCapybaraWrap)
        val navCoach = findViewById<View>(R.id.navCoach)
        val navSettings = findViewById<View>(R.id.navSettings)

        navCalendar?.setOnClickListener {
            setSelectedNav(R.id.navCalendar)
            Toast.makeText(this, "Màn Lịch đang phát triển", Toast.LENGTH_SHORT).show()
        }

        navJournal?.setOnClickListener {
            setSelectedNav(R.id.navJournal)
            Toast.makeText(this, "Màn Nhật ký đang phát triển", Toast.LENGTH_SHORT).show()
        }

        navCapybaraWrap?.setOnClickListener {
            Toast.makeText(this, "Kapipii chào bạn!", Toast.LENGTH_SHORT).show()
        }

        navCoach?.setOnClickListener {
            setSelectedNav(R.id.navCoach)
            Toast.makeText(this, "Màn AI Coach đang phát triển", Toast.LENGTH_SHORT).show()
        }

        navSettings?.setOnClickListener {
            openFragment(CaiDatFragment(), R.id.navSettings)
        }
    }

    private fun openFragment(fragment: Fragment, selectedNavId: Int) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
        setSelectedNav(selectedNavId)
    }

    private fun setSelectedNav(selectedId: Int) {
        listOf(
            R.id.navCalendar,
            R.id.navJournal,
            R.id.navCoach,
            R.id.navSettings
        ).forEach { id ->
            findViewById<View>(id)?.isSelected = (id == selectedId)
        }
    }
}