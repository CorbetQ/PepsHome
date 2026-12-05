package fr.pepshome.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import java.io.File

private fun image(context:Context,file:HomeFile):Bitmap {
    if(file.mime=="application/pdf"){
        val temp=File.createTempFile("ocr-",".pdf",context.cacheDir)
        try{
            temp.writeBytes(file.content)
            return ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY).use{fd->
                PdfRenderer(fd).use{pdf->pdf.openPage(0).use{page->
                    val ratio=1800f/maxOf(page.width,page.height)
                    Bitmap.createBitmap((page.width*ratio).toInt().coerceAtLeast(1),(page.height*ratio).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888).also{
                        it.eraseColor(Color.WHITE);page.render(it,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }}
            }
        }finally{temp.delete()}
    }
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeByteArray(file.content,0,file.content.size,opts)
    require(opts.outWidth>0 && opts.outHeight>0){"Image illisible."}
    opts.inJustDecodeBounds=false;opts.inSampleSize=1
    while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize>2200)opts.inSampleSize*=2
    return requireNotNull(BitmapFactory.decodeByteArray(file.content,0,file.content.size,opts))
}
suspend fun recognizeLocal(context:Context,file:HomeFile):String=withContext(Dispatchers.IO){
    val bitmap=image(context,file)
    val recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try{
        suspendCoroutine {continuation->recognizer.process(InputImage.fromBitmap(bitmap,0))
            .addOnSuccessListener{continuation.resume(it.text.take(2000))}
            .addOnFailureListener{continuation.resumeWithException(it)}}
    }finally{recognizer.close();bitmap.recycle()}
}
