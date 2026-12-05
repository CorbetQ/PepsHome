package fr.pepshome.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal const val distribution = "https://raw.githubusercontent.com/CorbetQ/PepsHome/"
data class Delivery(val code: Int, val version: String, val digest: String, val channel: String) {
    val url get() = distribution + "v" + version + "/downloads/v" + version + "/PepsHome-" + version + "-" + channel + ".apk"
}
internal fun parseDelivery(text: String, channel: String): Delivery? {
    val entry = JSONObject(text).getJSONObject("channels").optJSONObject(channel) ?: return null
    val release = Delivery(entry.getInt("versionCode"),entry.getString("versionName"),entry.getString("sha256"),channel)
    require(release.code > 0 && Regex("[0-9]+\\.[0-9]+\\.[0-9]+").matches(release.version)
        && Regex("[a-f0-9]{64}").matches(release.digest) && channel in setOf("debug","release")) { "Catalogue de mise à jour invalide." }
    return release
}
private fun connection(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 10000; readTimeout = 20000; instanceFollowRedirects = false; useCaches = false
}
internal suspend fun checkRelease(): Delivery? = withContext(Dispatchers.IO) {
    val conn=connection(distribution+"main/downloads/updates.json")
    try {
        check(conn.responseCode==200) { "Catalogue indisponible. Réessayez plus tard." }
        val text=conn.inputStream.bufferedReader().use { r ->
            val buf=CharArray(8192); val out=StringBuilder()
            while(true) { val n=r.read(buf); if(n<0) break; out.append(buf,0,n); require(out.length<=16384) }
            out.toString()
        }
        parseDelivery(text,if(BuildConfig.DEBUG) "debug" else "release")
    } finally { conn.disconnect() }
}

@Suppress("DEPRECATION")
internal suspend fun downloadRelease(context: Context, release: Delivery): File = withContext(Dispatchers.IO) {
    require(release.code>BuildConfig.VERSION_CODE)
    val dir=File(context.cacheDir,"updates").apply { mkdirs() }
    val temp=File.createTempFile("update-",".apk",dir)
    val conn=connection(release.url)
    try {
        check(conn.responseCode==200) { "Téléchargement indisponible." }
        val hash=MessageDigest.getInstance("SHA-256")
        conn.inputStream.use { input -> temp.outputStream().use { out ->
            val buf=ByteArray(32768); var total=0L
            while(true) { val n=input.read(buf); if(n<0) break; total+=n
                require(total<=160L*1024*1024) { "Fichier trop volumineux." }
                hash.update(buf,0,n); out.write(buf,0,n) }
        } }
        check(hash.digest().joinToString("") { "%02x".format(it) }==release.digest) { "Empreinte de l’APK incorrecte." }
        val pm=context.packageManager
        val archive=requireNotNull(pm.getPackageArchiveInfo(temp.path,PackageManager.GET_SIGNATURES)) { "APK illisible." }
        val installed=pm.getPackageInfo(context.packageName,PackageManager.GET_SIGNATURES)
        val code=if(Build.VERSION.SDK_INT>=28) archive.longVersionCode else archive.versionCode.toLong()
        check(archive.packageName==context.packageName && code==release.code.toLong() &&
            !archive.signatures.isNullOrEmpty() && archive.signatures?.toSet()==installed.signatures?.toSet()) {
            "Cet APK ne correspond pas à la signature ou à la version attendue."
        }
        val file=File(dir,"PepsHome-"+release.code+".apk")
        check(temp.renameTo(file)) { "Échec de préparation du fichier." }
        file
    } finally { conn.disconnect(); temp.delete() }
}
internal fun installer(context: Context, file: File) {
    val uri=FileProvider.getUriForFile(context,context.packageName+".updates",file)
    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}
