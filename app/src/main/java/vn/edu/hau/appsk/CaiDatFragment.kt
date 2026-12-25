package vn.edu.hau.appsk

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import java.util.TimeZone

class CaiDatFragment : Fragment(R.layout.caidat) {

    private lateinit var prefs: SettingsPrefs

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val swReminder = view?.findViewById<SwitchCompat>(R.id.swReminder)
            if (granted) {
                prefs.reminderEnabled = true
                swReminder?.isChecked = true
                Toast.makeText(requireContext(), "Đã bật nhắc nhở thông báo", Toast.LENGTH_SHORT).show()
            } else {
                prefs.reminderEnabled = false
                swReminder?.isChecked = false
                Toast.makeText(requireContext(), "Bạn chưa cấp quyền thông báo", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = SettingsPrefs(requireContext())

        bindProfileStats(view)
        setupSwitches(view)
        setupRows(view)
    }

    private fun bindProfileStats(view: View) {
        view.findViewById<TextView>(R.id.tvName).text = "Nguyễn Thị Hoài Anh"
        view.findViewById<TextView>(R.id.tvEmail).text = "Ha34@gmail.com"
        view.findViewById<TextView>(R.id.tvCurrentStreak).text = "12"
        view.findViewById<TextView>(R.id.tvBestStreak).text = "48"
        view.findViewById<TextView>(R.id.tvCompletionRate).text = "88%"
    }

    private fun setupSwitches(view: View) {
        val swReminder = view.findViewById<SwitchCompat>(R.id.swReminder)
        val swChatHistory = view.findViewById<SwitchCompat>(R.id.swChatHistory)

        swReminder.isChecked = prefs.reminderEnabled
        swChatHistory.isChecked = prefs.saveChatHistory

        swReminder.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPermission = ContextCompat.checkSelfPermission(
                    requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasPermission) {
                    requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return@setOnCheckedChangeListener
                }
            }
            prefs.reminderEnabled = isChecked
        }

        swChatHistory.setOnCheckedChangeListener { _, isChecked ->
            prefs.saveChatHistory = isChecked
            Toast.makeText(
                requireContext(),
                if (isChecked) "Đã bật lưu lịch sử chat" else "Đã tắt lưu lịch sử chat",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun findFirstTextView(view: View): TextView? {
        if (view is TextView) return view
        if (view !is ViewGroup) return null
        for (i in 0 until view.childCount) {
            val found = findFirstTextView(view.getChildAt(i))
            if (found != null) return found
        }
        return null
    }

    private fun setupRows(view: View) {
        val rowTimezone = view.findViewById<View>(R.id.rowTimezone)
        val tvTimezone = findFirstTextView(rowTimezone)

        fun updateTimezoneLabel() {
            val offsetLabel = when (prefs.timezoneId) {
                "Asia/Tokyo" -> "GMT+9"
                "Asia/Singapore" -> "GMT+8"
                "Europe/London" -> "GMT+0"
                else -> "GMT+7"
            }
            tvTimezone?.text = "Đổi múi giờ ($offsetLabel)"
        }
        updateTimezoneLabel()

        rowTimezone.setOnClickListener {
            val labels = arrayOf(
                "Việt Nam (GMT+7)",
                "Singapore (GMT+8)",
                "Nhật Bản (GMT+9)",
                "UTC (GMT+0)"
            )
            val ids = arrayOf("Asia/Bangkok", "Asia/Singapore", "Asia/Tokyo", "Europe/London")
            val currentIdx = ids.indexOf(prefs.timezoneId).coerceAtLeast(0)

            AlertDialog.Builder(requireContext())
                .setTitle("Chọn múi giờ")
                .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                    prefs.timezoneId = ids[which]
                    TimeZone.setDefault(TimeZone.getTimeZone(ids[which]))
                    updateTimezoneLabel()
                    dialog.dismiss()
                }
                .show()
        }

        val rowArchived = view.findViewById<View>(R.id.rowArchived)
        val tvArchived = findFirstTextView(rowArchived)

        fun updateArchivedLabel() {
            tvArchived?.text = "Thói quen lưu trữ (${prefs.archivedCount})"
        }
        updateArchivedLabel()

        rowArchived.setOnClickListener {
            val sampleHabits = arrayOf("Đọc sách 15 phút", "Uống 2L nước", "Đi bộ tối", "Viết nhật ký")
            AlertDialog.Builder(requireContext())
                .setTitle("Thói quen lưu trữ (${prefs.archivedCount})")
                .setItems(sampleHabits) { _, which ->
                    if (prefs.archivedCount > 0) {
                        prefs.archivedCount -= 1
                        updateArchivedLabel()
                        Toast.makeText(
                            requireContext(),
                            "Đã khôi phục: ${sampleHabits[which]}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .setNegativeButton("Đóng", null)
                .show()
        }

        view.findViewById<View>(R.id.rowAiPolicy).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Giới hạn & Chính sách AI")
                .setMessage(
                    "• Coach AI chỉ hỗ trợ gợi ý thói quen, không thay thế tư vấn y tế.\n" +
                            "• Khi tắt 'Lưu lịch sử chat', hội thoại mới sẽ không lưu vào bộ nhớ cục bộ."
                )
                .setPositiveButton("Đã hiểu", null)
                .show()
        }

        view.findViewById<View>(R.id.rowResetPassword).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Đặt lại mật khẩu")
                .setMessage("Gửi liên kết đặt lại mật khẩu tới Ha34@gmail.com?")
                .setPositiveButton("Gửi") { _, _ ->
                    Toast.makeText(
                        requireContext(),
                        "Đã gửi email đặt lại mật khẩu",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        view.findViewById<View>(R.id.btnLogout).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc muốn đăng xuất khỏi tài khoản?")
                .setPositiveButton("Đăng xuất") { _, _ ->
                    val intent = requireActivity().packageManager
                        .getLaunchIntentForPackage(requireContext().packageName)
                    intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    if (intent != null) startActivity(intent)
                    requireActivity().finish()
                }
                .setNegativeButton("Hủy", null)
                .show()
        }
    }
}