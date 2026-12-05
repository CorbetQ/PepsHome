package fr.pepshome.app

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.*
import java.util.concurrent.TimeUnit

class Reminder(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val key = inputData.getString("inspection") ?: return Result.failure()
        val visit = HomeDb.get(applicationContext).inspection(key) ?: return Result.success()
        if (!visit.reminder || visit.at != inputData.getLong("at", -1) ||
            visit.at <= System.currentTimeMillis()) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && applicationContext.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("visits", "États des lieux", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(applicationContext, HomeActivity::class.java)
            .putExtra("home", visit.homeId)
        val tap = PendingIntent.getActivity(applicationContext, key.hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(key, 1, Notification.Builder(applicationContext, "visits")
            .setSmallIcon(R.drawable.ic_notification).setContentTitle("État des lieux de sortie")
            .setContentText("Votre rendez-vous approche.").setContentIntent(tap).setAutoCancel(true).build())
        return Result.success()
    }
    companion object {
        fun schedule(context: Context, visit: Inspection) {
            val work = WorkManager.getInstance(context)
            val name = "inspection-" + visit.id
            if (!visit.reminder || visit.at <= System.currentTimeMillis()) {
                work.cancelUniqueWork(name)
                return
            }
            val delay = (visit.at - System.currentTimeMillis() - TimeUnit.HOURS.toMillis(1)).coerceAtLeast(0)
            val request = OneTimeWorkRequestBuilder<Reminder>().setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf("inspection" to visit.id, "at" to visit.at)).build()
            work.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
