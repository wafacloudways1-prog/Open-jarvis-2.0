package com.openjarvis.next.automation

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.openjarvis.next.JarvisApplication
import com.openjarvis.next.MainActivity
import com.openjarvis.next.R
import com.openjarvis.next.data.RoutineEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

class RoutineScheduler(private val context: Context) {

    fun schedule(routine: RoutineEntity) {
        if (!routine.enabled || routine.triggerType != "TIME") {
            cancel(routine.id)
            return
        }
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, routine.hour)
            set(Calendar.MINUTE, routine.minute)
            set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val input = Data.Builder()
            .putLong("routine_id", routine.id)
            .putString("routine_name", routine.name)
            .putString("command_prompt", routine.commandPrompt)
            .putBoolean("require_confirmation", routine.requireConfirmation)
            .build()

        val request = PeriodicWorkRequestBuilder<RoutineWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "jarvis_routine_${routine.id}",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel(routineId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("jarvis_routine_$routineId")
    }
}

class RoutineWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? JarvisApplication ?: return Result.failure()
        val routineId = inputData.getLong("routine_id", -1L)
        val name = inputData.getString("routine_name").orEmpty().ifBlank { "Scheduled Routine" }
        val command = inputData.getString("command_prompt").orEmpty()
        val requireConfirm = inputData.getBoolean("require_confirmation", true)

        if (routineId > 0) {
            app.repository.markRoutineTriggered(routineId)
        }
        app.repository.logEvent(
            stage = "EXECUTION",
            message = "Routine triggered: $name",
            commandText = command,
            status = "INFO"
        )
        postRoutineNotification(name, command, requireConfirm)
        if (!requireConfirm && command.isNotBlank()) {
            app.agent.submitCommand(command, source = "ROUTINE")
        }
        return Result.success()
    }

    private fun postRoutineNotification(title: String, command: String, needsConfirm: Boolean) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "jarvis_routines_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    applicationContext.getString(R.string.routine_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            title.hashCode(),
            Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Routine: $title")
            .setContentText(if (needsConfirm) "Tap to confirm: $command" else "Executed: $command")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(title.hashCode(), notif)
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? JarvisApplication ?: return
        CoroutineScope(Dispatchers.IO).launch {
            app.repository.getEnabledRoutines().forEach { routine ->
                app.routineScheduler.schedule(routine)
            }
        }
    }
}
