package fr.pepshome.app

import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.*
import org.json.*
import java.io.OutputStream
import java.util.zip.*

private fun previewImage(data:ByteArray):Bitmap{
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeByteArray(data,0,data.size,opts);require(opts.outWidth>0&&opts.outHeight>0){"Image illisible."}
    opts.inJustDecodeBounds=false
    while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize.coerceAtLeast(1)>1800)opts.inSampleSize=opts.inSampleSize.coerceAtLeast(1)*2
    return requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,opts))
}
internal fun boxToken(home:String,box:String)="pepshome:box:$home:$box"
private fun boxBitmap(token:String):Bitmap{
    val code=QRCodeWriter().encode(token,BarcodeFormat.QR_CODE,320,320)
    val pixels=IntArray(code.width*code.height){i->if(code[i%code.width,i/code.width])Color.BLACK else Color.WHITE}
    return Bitmap.createBitmap(pixels,code.width,code.height,Bitmap.Config.ARGB_8888)
}
private fun readCode(image:Bitmap):String{
    val pixels=IntArray(image.width*image.height);image.getPixels(pixels,0,image.width,0,0,image.width,image.height)
    return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width,image.height,pixels))),
        mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),DecodeHintType.TRY_HARDER to true)).text
}
private inline fun withPdf(block:(PdfDocument)->Unit){val doc=PdfDocument();try{block(doc)}finally{doc.close()}}
private fun pdf(out:OutputStream,draw:(Canvas)->Unit){
    withPdf{doc->val p=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create());draw(p.canvas);doc.finishPage(p);doc.writeTo(out)}
}
private fun caption(canvas:Canvas,value:String,x:Float,y:Float,width:Int,size:Float=15f):Float {
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=size;color=Color.rgb(48,37,58)}
    var line=y
    for(paragraph in value.lines()){var rest=paragraph
        while(rest.isNotEmpty()){val n=paint.breakText(rest,true,width.toFloat(),null).coerceAtLeast(1);canvas.drawText(rest.take(n),x,line,paint);rest=rest.drop(n);line+=size+4}
    };return line
}
@Composable
internal fun BoxLabel(home:Home,box:Entry,rows:List<Entry>){
    val ctx=LocalContext.current;var shown by remember(box.id){mutableStateOf(false)};var note by remember{mutableStateOf("")}
    val image=remember(home.id,box.id){boxBitmap(boxToken(home.id,box.id))}
    val destination=rows.find{it.id==box.value("destination")}?.name?:box.value("room").ifBlank{"Destination à préciser"}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->if(uri!=null)runCatching{
        requireNotNull(ctx.contentResolver.openOutputStream(uri)).use{out->pdf(out){c->
            caption(c,destination,40f,65f,500,24f);c.drawBitmap(image,null,Rect(100,160,490,550),null)
        }};note="Étiquette exportée."}.onFailure{note="Export impossible."}}
    AtelierLink(onClick={shown=true}){Text("Étiquette QR privée")}
    if(shown)AtelierDialog(onDismissRequest={shown=false},title={Text(destination)},text={Column{
        Image(image.asImageBitmap(),"QR du carton",Modifier.fillMaxWidth().height(220.dp));Text("Le contenu reste dans le dossier du logement.");AtelierNotice(note)
    }},confirmButton={AtelierButton(onClick={save.launch("Etiquette-carton.pdf")}){Text("Exporter pour impression")}},dismissButton={AtelierLink(onClick={shown=false}){Text("Fermer")}})
}
@Composable
internal fun ScanBox(home:Home,rows:List<Entry>,open:(Entry)->Unit){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();var note by remember{mutableStateOf("")}
    val scan=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{try{
        val token=withContext(Dispatchers.IO){val b=previewImage(limited(requireNotNull(ctx.contentResolver.openInputStream(uri)),16*1024*1024));try{readCode(b)}finally{b.recycle()}}
        val item=rows.singleOrNull{it.kind=="box" && token==boxToken(home.id,it.id)}?:error("Ce carton ne figure pas dans le logement actif.")
        open(item)
    }catch(e:Exception){note=e.localizedMessage?:"QR illisible."}}}
    AtelierOutline(onClick={scan.launch(arrayOf("image/*"))}){Text("Lire la photo d’une étiquette")};AtelierNotice(note)
}
@Composable
internal fun MeterPhoto(onNumber:(String)->Unit){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    var candidates by remember{mutableStateOf(emptyList<String>())};var note by remember{mutableStateOf("")}
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{
        try{val raw=withContext(Dispatchers.IO){limited(requireNotNull(ctx.contentResolver.openInputStream(uri)),16*1024*1024)}
            val text=recognizeLocal(ctx,HomeFile("","",0,"image/jpeg",raw))
            candidates=Regex("""(?<!\d)\d{1,9}(?:[.,]\d{1,6})?(?!\d)""").findAll(text).map{it.value.replace(',','.')}.distinct().take(12).toList()
            note=if(candidates.isEmpty())"Aucun index lisible. Saisissez-le manuellement." else "Choisissez puis vérifiez l’index avant d’enregistrer."
        }catch(e:Exception){note="Photo illisible. La saisie manuelle reste disponible."}
    }}
    AtelierOutline(onClick={pick.launch(arrayOf("image/*"))}){Text("Lire une photo du compteur")};AtelierNotice(note)
    candidates.forEach{n->AtelierLink(onClick={onNumber(n);candidates=emptyList()}){Text(n)}}
}
@Composable
internal fun ConditionPhotos(dao:HomeStore,home:Home,item:Entry,rows:List<Entry>){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();var shown by remember{mutableStateOf(false)}
    var images by remember(item){mutableStateOf(emptyList<Pair<String,Bitmap?>>())};var note by remember{mutableStateOf("")}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->if(uri!=null)scope.launch{try{
        withContext(Dispatchers.IO){requireNotNull(ctx.contentResolver.openOutputStream(uri)).use{out->
            withPdf{doc->
                var index=1;var page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,index).create())
                val room=rows.find{it.id==item.value("room")}?.name.orEmpty()
                caption(page.canvas,home.name+" · "+room,30f,40f,535);caption(page.canvas,item.name,30f,120f,535,20f)
                for((i,pair) in images.withIndex()){val x=30+i*275;caption(page.canvas,pair.first,x.toFloat(),215f,250)
                    pair.second?.let{b->val scale=minOf(250f/b.width,280f/b.height);page.canvas.drawBitmap(b,null,RectF(x.toFloat(),230f,x+scale*b.width,230+scale*b.height),Paint(Paint.FILTER_BITMAP_FLAG))}
                }
                var y=555f;val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=14f}
                for(line in item.value("notes").lines()){var rest=line;do{
                    if(y>790){doc.finishPage(page);page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,++index).create());y=45f}
                    val n=paint.breakText(rest,true,530f,null).coerceAtLeast(1);page.canvas.drawText(rest.take(n),30f,y,paint);y+=20;rest=rest.drop(n)
                }while(rest.isNotEmpty())};doc.finishPage(page);doc.writeTo(out)
            }
        }};note="Comparatif PDF exporté."
    }catch(e:Exception){note="Export impossible."}}}
    AtelierLink(onClick={shown=true}){Text("Comparer les photos")}
    if(shown){
        LaunchedEffect(item){try{images=listOf("before" to "Entrée","after" to "Sortie").map{(k,title)->
            val file=item.value(k).takeIf{it.isNotBlank()}?.let{dao.file(home.id,it)}
            require(file==null || file.mime.startsWith("image/")){"Choisissez un document photo."}
            title to file?.let{withContext(Dispatchers.IO){previewImage(it.content)}}
        }}catch(e:Exception){note=e.localizedMessage.orEmpty()}}
        AtelierDialog(onDismissRequest={shown=false},title={Text(item.name)},text={Column{images.forEach{(label,b)->Text(label);if(b!=null)Image(b.asImageBitmap(),label,Modifier.fillMaxWidth().height(170.dp))else Text("Photo à joindre")}
            Text(item.value("notes"));AtelierNotice(note)}},confirmButton={AtelierButton(enabled=images.any{it.second!=null},onClick={save.launch("Comparatif.pdf")}){Text("Exporter le PDF")}},dismissButton={AtelierLink(onClick={shown=false}){Text("Fermer")}})
    }
}
@Composable
internal fun InterventionPack(dao:HomeStore,home:Home,rows:List<Entry>,sections:List<Section>){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();var open by remember{mutableStateOf(false)}
    val choices=remember(home.id){mutableStateListOf<String>()};var review by remember{mutableStateOf(false)};var note by remember{mutableStateOf("")}
    val eligible=rows.filter{it.kind in setOf("document","asset","room","furniture","layout","repair")}
    val selection=eligible.filter{it.id in choices}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->if(uri!=null)scope.launch{try{
        withContext(Dispatchers.IO){ZipOutputStream(requireNotNull(ctx.contentResolver.openOutputStream(uri))).use{zip->
            val description=selection.joinToString("\n\n"){r->(listOf(r.name)+sections.first{it.key==r.kind}.fields.filter{it.key in setOf("serial","model","brand","width","depth","surface","notes") && r.value(it.key).isNotBlank()}.map{it.label+" · "+r.value(it.key)}).joinToString("\n")}
            zip.putNextEntry(ZipEntry("Intervention.txt"));zip.write(description.toByteArray());zip.closeEntry()
            for(r in selection.filter{it.kind=="document"}){val f=dao.file(home.id,r.id)?:error("Pièce absente : "+r.name)
                val safe=r.name.replace(Regex("[^\\p{L}0-9 _-]"),"_").take(60)
                zip.putNextEntry(ZipEntry(safe+"-"+r.id+"."+f.mime.substringAfter('/')));zip.write(f.content);zip.closeEntry()}
        }};note="Dossier exporté. Vous choisissez ensuite son destinataire.";open=false
    }catch(e:Exception){note=e.localizedMessage.orEmpty()}}}
    AtelierOutline(onClick={open=true;review=false;choices.clear()}){Text("Préparer un dossier d’intervention")}
    if(open)AtelierDialog(onDismissRequest={open=false},title={Text(if(review)"Relire la sélection" else "Dossier d’intervention")},text={Column{
        if(!review)eligible.forEach{r->AtelierCheck(r.name,r.id in choices){if(it)choices.add(r.id)else choices.remove(r.id)}}
        else selection.forEach{r->Text(r.name);r.data.filterKeys{it in setOf("serial","model","brand","width","depth","surface","notes")}.values.forEach{Text(it)}}
        AtelierNotice(note)
    }},confirmButton={AtelierButton(enabled=selection.isNotEmpty(),onClick={if(review)save.launch("Intervention.zip")else review=true}){Text(if(review)"Exporter la sélection" else "Relire")}},dismissButton={AtelierLink(onClick={if(review)review=false else open=false}){Text(if(review)"Modifier" else "Annuler")}})
    if(!open)AtelierNotice(note)
}
