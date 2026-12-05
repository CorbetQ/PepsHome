package fr.pepshome.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.*
import androidx.work.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Entity(tableName="accountRows",primaryKeys=["account","kind","id"])
data class CachedRow(val account:String,val kind:String,val id:String,val payload:String,val remote:Int=0,
    val generation:Int=0,val dirty:Boolean=false,val deleted:Boolean=false,val conflict:Boolean=false)
@Dao interface CacheDao {
    @Query("SELECT * FROM accountRows WHERE account=:account AND kind=:kind AND deleted=0 ORDER BY id")
    fun observe(account:String,kind:String):Flow<List<CachedRow>>
    @Query("SELECT * FROM accountRows WHERE account=:account AND kind=:kind AND id=:id")
    fun observeOne(account:String,kind:String,id:String):Flow<CachedRow?>
    @Query("SELECT * FROM accountRows WHERE account=:account AND kind=:kind AND id=:id")
    suspend fun one(account:String,kind:String,id:String):CachedRow?
    @Query("SELECT * FROM accountRows WHERE account=:account AND dirty=1") fun changes(account:String):Flow<List<CachedRow>>
    @Query("SELECT * FROM accountRows WHERE account=:account AND dirty=1 ORDER BY kind DESC,id")
    suspend fun pending(account:String):List<CachedRow>
    @Query("SELECT * FROM accountRows WHERE account=:account AND kind=:kind") suspend fun all(account:String,kind:String):List<CachedRow>
    @Upsert suspend fun put(row:CachedRow)
    @Query("DELETE FROM accountRows WHERE account=:account AND kind=:kind AND id=:id") suspend fun remove(account:String,kind:String,id:String)
    @Query("DELETE FROM accountRows WHERE account=:account AND id=:id") suspend fun removeProperty(account:String,id:String)
}
@Database(entities=[CachedRow::class],version=1,exportSchema=false)
abstract class AccountDatabase:RoomDatabase(){abstract fun cache():CacheDao
    companion object{
        @Volatile private var instance:AccountDatabase?=null
        fun get(context:Context)=instance?:synchronized(this){instance?:Room.databaseBuilder(context.applicationContext,AccountDatabase::class.java,"pepshome-accounts.db").build().also{instance=it}}
    }
}
internal class SessionVault(context:Context){
    private val preferences=context.getSharedPreferences("account-session",Context.MODE_PRIVATE)
    private val alias="pepshome.session.v1"
    private fun key():SecretKey{
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun write(id:String,a:String,r:String){
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key())}
        val bytes=cipher.doFinal(JSONObject().put("id",id).put("access",a).put("refresh",r).toString().toByteArray())
        check(preferences.edit().putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP))
            .putString("data",Base64.encodeToString(bytes,Base64.NO_WRAP)).commit())
    }
    fun read():JSONObject?{
        val data=preferences.getString("data",null)?:return null
        val iv=Base64.decode(preferences.getString("iv",""),Base64.DEFAULT)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv))}
        return JSONObject(String(cipher.doFinal(Base64.decode(data,Base64.DEFAULT)),Charsets.UTF_8))
    }
    fun clear(){check(preferences.edit().clear().commit())}
}
class HomeSync(context:Context,params:WorkerParameters):CoroutineWorker(context,params){
    override suspend fun doWork():Result {
        return try{
            val store=AccountStore.restore(applicationContext)?:return Result.success()
            if(store.accountId==inputData.getString("account")) store.flush()
            Result.success()
        }catch(e:ApiFailure){if(e.status>=500 || e.status==429)Result.retry() else Result.failure()}
        catch(e:java.io.IOException){Result.retry()}
    }
    companion object {
        fun enqueue(context:Context,account:String){
            val job=OneTimeWorkRequestBuilder<HomeSync>().setInputData(workDataOf("account" to account))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build()
            WorkManager.getInstance(context).enqueueUniqueWork("home-sync-"+account,ExistingWorkPolicy.APPEND_OR_REPLACE,job)
        }
    }
}
