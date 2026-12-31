package vn.edu.hau.habit

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

object HealthConnectSteps {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    interface Callback {
        fun onSuccess(steps: Long)
        fun onError(message: String)
        fun onPermissionMissing()
    }

    @JvmStatic
    fun requiredPermissions(): Set<String> = setOf(HealthPermission.getReadPermission(StepsRecord::class))

    @JvmStatic
    fun permissionContract(): ActivityResultContract<Set<String>, Set<String>> =
        PermissionController.createRequestPermissionResultContract()

    @JvmStatic
    fun isAvailable(context: Context): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    @JvmStatic
    fun settingsIntent(context: Context): Intent? = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.healthdata")

    @JvmStatic
    fun readToday(context: Context, callback: Callback) {
        scope.launch {
            try {
                val client = HealthConnectClient.getOrCreate(context)
                val readStepsPermission = requiredPermissions().first()
                if (!client.permissionController.getGrantedPermissions().contains(readStepsPermission)) {
                    withContext(Dispatchers.Main) { callback.onPermissionMissing() }
                    return@launch
                }
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val start = today.atStartOfDay(zone).toInstant()
                val end = today.plusDays(1).atStartOfDay(zone).toInstant()
                val result = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(start, end)
                    )
                )
                val steps = result[StepsRecord.COUNT_TOTAL] ?: 0L
                withContext(Dispatchers.Main) { callback.onSuccess(steps) }
            } catch (error: Exception) {
                withContext(Dispatchers.Main) {
                    callback.onError(error.message ?: "Không đọc được số bước từ Health Connect.")
                }
            }
        }
    }
}





