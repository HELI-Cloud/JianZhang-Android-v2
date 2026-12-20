package com.jianzhang.feature.record

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

@Composable
internal fun ReceiptField(vm:RecordViewModel,state:RecordUiState) {
    val scope=rememberCoroutineScope()
    val resolver=LocalContext.current.contentResolver
    var error by remember {mutableStateOf(false)}
    val busy=state.attaching
    val previous by produceState<String?>(null,vm) {value=vm.existingReceipt().orEmpty()}
    val photos=remember(previous,state.attachment) {
        (state.attachment ?: previous).orEmpty().split('|').filter { it.isNotBlank() }
    }
    var index by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var replace by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val selected=index.coerceIn(0,maxOf(0,photos.lastIndex))
    val data=photos.getOrNull(selected)
    val enabled=!busy && !state.saving && previous!=null
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null && !state.saving && !busy) scope.launch {
            vm.setAttaching(true)
            error=false
            try {
                val encoded=withContext(Dispatchers.IO) {
                    val options=BitmapFactory.Options().apply {inJustDecodeBounds=true;inSampleSize=1}
                    requireNotNull(resolver.openInputStream(uri)).use {BitmapFactory.decodeStream(it,null,options)}
                    require(options.outWidth in 1..30000 && options.outHeight in 1..30000)
                    while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>1600) options.inSampleSize*=2
                    options.inJustDecodeBounds=false
                    val bmp=requireNotNull(resolver.openInputStream(uri)).use {requireNotNull(BitmapFactory.decodeStream(it,null,options))}
                    val stream=ByteArrayOutputStream()
                    for(q in listOf(86,68,48,30,20)) {
                        stream.reset()
                        check(bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG,q,stream))
                        if(stream.size()<=160000) break
                    }
                    require(stream.size()<=160000)
                    Base64.encodeToString(stream.toByteArray(),Base64.NO_WRAP)
                }
                // The picker may return before the restored activity reloads existing photos.
                val updated=(state.attachment ?: previous ?: vm.existingReceipt()).orEmpty()
                    .split('|').filter { it.isNotBlank() }.toMutableList()
                val slot=index.coerceIn(0,maxOf(0,updated.lastIndex))
                if(replace && slot in updated.indices) updated[slot]=encoded
                else { updated.add(encoded); index=updated.lastIndex }
                val combined=updated.joinToString("|")
                require(updated.size<=3 && combined.length<=880000)
                vm.attach(combined)
            } catch(e:CancellationException) {throw e}
            catch(_:Exception){error=true} finally {vm.setAttaching(false)}
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        if(photos.size>1) photos.indices.forEach { i ->
            FilterChip(selected==i,{index=i},{Text("第 ${i+1} 张")},enabled=enabled)
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton({replace=false;launcher.launch("image/*")},enabled=enabled && photos.size<3) {
            Text(if(busy)"压缩中…" else "＋ 票据 (${photos.size}/3)")
        }
        if(data!=null) {
            TextButton({replace=true;launcher.launch("image/*")},enabled=enabled) { Text("替换本张") }
            TextButton({vm.attach(photos.filterIndexed { i,_ -> i!=selected }.joinToString("|"))},enabled=enabled) { Text("移除本张") }
        }
    }
    if(error) Text("无法读取或图片过大",color=MaterialTheme.colorScheme.error)
    if(!data.isNullOrBlank()) {
        val bitmap by produceState<android.graphics.Bitmap?>(null,data) {
            value=null
            value=withContext(Dispatchers.Default) {
                runCatching {
                    val bytes=Base64.decode(data,Base64.NO_WRAP)
                    val opts=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
                    require(opts.outWidth in 1..1600 && opts.outHeight in 1..1600)
                    BitmapFactory.decodeByteArray(bytes,0,bytes.size)
                }.getOrNull()
            }
        }
        var open by remember(data) {mutableStateOf(false)}
        bitmap?.let { Image(it.asImageBitmap(),"票据图片",Modifier.fillMaxWidth().heightIn(max=if(open) 650.dp else 112.dp).clickable {open=!open}) }
        Text("保存压缩副本，随账本备份导出",style=MaterialTheme.typography.labelSmall)
    }
}
