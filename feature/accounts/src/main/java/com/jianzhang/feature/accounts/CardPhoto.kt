package com.jianzhang.feature.accounts
import androidx.core.graphics.scale

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.*

internal fun photoSource(context:Context,uri:Uri):Bitmap {
    val options=BitmapFactory.Options().apply {inJustDecodeBounds=true; inSampleSize=1}
    val resolver=context.contentResolver
    requireNotNull(resolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it,null,options) }
    require(options.outWidth in 1..30000 && options.outHeight in 1..30000)
    while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>1024) options.inSampleSize*=2
    options.inJustDecodeBounds=false
    val src=requireNotNull(resolver.openInputStream(uri)).use {requireNotNull(BitmapFactory.decodeStream(it,null,options))}
    return src
}

internal fun cropCard(src:Bitmap,zoom:Float,x:Float,y:Float):Bitmap {
    val w=(minOf(src.width,src.height*2)/zoom).toInt().coerceAtLeast(1)
    val h=(w/2).coerceAtLeast(1)
    return Bitmap.createBitmap(src,((src.width-w)*x.coerceIn(0f,1f)).toInt(),
        ((src.height-h)*y.coerceIn(0f,1f)).toInt(),w,h)
}

internal fun photoData(crop:Bitmap):String {
    val thumb=crop.scale(600,300,true)
    val bytes=ByteArrayOutputStream()
    for(q in listOf(84,67,50,30)) {
        bytes.reset()
        check(thumb.compress(Bitmap.CompressFormat.JPEG,q,bytes))
        if(bytes.size()<=90000) break
    }
    require(bytes.size()<=90000)
    return Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP)
}

@Composable
internal fun CardPhoto(data:String,opacity:Float,modifier:Modifier) {
    if(data.isEmpty() || data.length>120000) return
    val photo by produceState<Bitmap?>(null,data) {
        value=withContext(Dispatchers.Default) {
            runCatching {
                val raw=Base64.decode(data,Base64.NO_WRAP)
                val opts=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                BitmapFactory.decodeByteArray(raw,0,raw.size,opts)
                require(opts.outWidth==600 && opts.outHeight==300)
                BitmapFactory.decodeByteArray(raw,0,raw.size)
            }.getOrNull()
        }
    }
    photo?.let { Image(it.asImageBitmap(),null,modifier,contentScale=ContentScale.Crop,alpha=opacity.coerceIn(0f,.7f)) }
}
