package fr.pepshome.app

import androidx.room.*
import java.io.InputStream
import java.io.ByteArrayOutputStream

@Entity(tableName="homeFiles",primaryKeys=["homeId","documentId"],foreignKeys=[
    ForeignKey(entity=Home::class,parentColumns=["id"],childColumns=["homeId"],onDelete=ForeignKey.CASCADE)])
data class HomeFile(val homeId:String,val documentId:String,val version:Int,val mime:String,val content:ByteArray)
fun readDocument(input:InputStream):Pair<String,ByteArray>{
    val bytes=input.use {stream->ByteArrayOutputStream().use {out->
        val buf=ByteArray(16384)
        while(true){val n=stream.read(buf);if(n<0)break;require(out.size()+n<=4*1024*1024){"Limite de 4 Mo par fichier."};out.write(buf,0,n)}
        out.toByteArray()
    }}
    fun starts(vararg signature:Int)=signature.indices.all{it<bytes.size && bytes[it].toInt() and 255==signature[it]}
    val mime=when{
        starts(37,80,68,70,45)->"application/pdf"
        starts(137,80,78,71,13,10,26,10)->"image/png"
        starts(255,216,255)->"image/jpeg"
        else->error("Formats acceptés : PDF, PNG et JPEG.")
    }
    return mime to bytes
}
