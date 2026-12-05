package fr.pepshome.app

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.*
import java.time.*
import java.util.concurrent.TimeUnit

fun reminderTime(row:Entry,zone:ZoneId,quietStart:Int,quietEnd:Int):Instant?{
    if(row.kind!="task" || row.value("remind") !in listOf("Le jour même","La veille"))return null
    val day=LocalDate.parse(row.value("postponed").ifBlank{row.value("day")})
    val target=if(row.value("remind")=="La veille")day.minusDays(1) else day
    val quiet=if(quietStart<quietEnd)9 in quietStart until quietEnd else if(quietStart>quietEnd)9>=quietStart||9<quietEnd else false
    val sendDay=if(quiet && quietStart>quietEnd && 9>=quietStart)target.plusDays(1) else target
    return sendDay.atTime(if(quiet)quietEnd else 9,0).atZone(zone).toInstant()
}
class MaintenanceAlert(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result{
        val home=inputData.getString("home")?:return Result.failure()
        val account=inputData.getString("account").orEmpty()
        val records=if(account=="guest")HomeDb.get(applicationContext).currentBook(home)?.records else{
            val store=AccountStore.restore(applicationContext)
            if(store?.accountId!=account)return Result.success()
            AccountDatabase.get(applicationContext).cache().one(account,"book",home)?.payload
        }?:return Result.success()
        val rows=unpack(records);val row=rows.find{it.id==inputData.getString("task")}?:return Result.success()
        val due=row.value("day")
        if(row.value("postponed").ifBlank{due}!=inputData.getString("due") || row.value("remind") !in listOf("Le jour même","La veille") ||
            rows.any{it.kind=="completion" && it.value("task")==row.id && it.value("day")==due})return Result.success()
        val prefs=applicationContext.getSharedPreferences("appearance",Context.MODE_PRIVATE)
        val now=LocalTime.now(ZoneId.of(inputData.getString("zone")?:"Europe/Paris")).hour
        val start=prefs.getInt("quietStart",21);val end=prefs.getInt("quietEnd",8)
        if((start<end && now in start until end)||(start>end && (now>=start || now<end)))return Result.retry()
        if(Build.VERSION.SDK_INT>=33 && applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return Result.success()
        val manager=applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("maintenance","Entretien",NotificationManager.IMPORTANCE_DEFAULT))
        val intent=Intent(applicationContext,HomeActivity::class.java).putExtra("home",home)
        val tap=PendingIntent.getActivity(applicationContext,row.id.hashCode(),intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(row.id,2,Notification.Builder(applicationContext,"maintenance").setContentTitle("Entretien prévu")
            .setSmallIcon(R.drawable.ic_notification).setContentText("Consultez les tâches de votre logement.").setContentIntent(tap).setAutoCancel(true).build())
        return Result.success()
    }
    companion object{
        fun reconcile(context:Context,home:Home,account:String,old:List<Entry>,next:List<Entry>){
            val work=WorkManager.getInstance(context)
            val prefs=context.getSharedPreferences("appearance",Context.MODE_PRIVATE)
            for(row in (next+old).filter{it.kind=="task"}.distinctBy{it.id}){
                val name="task-"+account+"-"+home.id+"-"+row.id
                val at=reminderTime(row,ZoneId.of(home.zone),prefs.getInt("quietStart",21),prefs.getInt("quietEnd",8))
                if(at==null || at<=Instant.now() || next.none{it.id==row.id} || next.any{it.kind=="completion" && it.value("task")==row.id && it.value("day")==row.value("day")}){
                    work.cancelUniqueWork(name);continue
                }
                val data=workDataOf("account" to account,"home" to home.id,"task" to row.id,"due" to row.value("postponed").ifEmpty{row.value("day")},"zone" to home.zone)
                work.enqueueUniqueWork(name,ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<MaintenanceAlert>()
                    .setInputData(data).setInitialDelay(Duration.between(Instant.now(),at).toMillis().coerceAtLeast(0),TimeUnit.MILLISECONDS).build())
            }
        }
    }
}
