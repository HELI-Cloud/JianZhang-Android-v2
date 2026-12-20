package com.jianzhang.feature.accounts
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures

import android.hardware.*
import kotlinx.coroutines.*
import androidx.compose.ui.draw.clip
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jianzhang.core.designsystem.*

internal val finishes = listOf("随主题","雾蓝","钛银","朱砂","墨绿","曜黑","玫瑰","深海","紫晶")
internal val pigments = listOf(Color.Transparent,Color(0xFF275A91),Color(0xFF445465),Color(0xFF942339),
    Color(0xFF1F5238),Color(0xFF161923),Color(0xFF964562),Color(0xFF134F62),Color(0xFF413C84))

@Composable
internal fun tiltState(): State<Float> {
    val enabled = LocalTiltEnabled.current
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val x = remember(enabled) { mutableFloatStateOf(0f) }
    DisposableEffect(owner, enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                x.floatValue = .75f*x.floatValue + .25f*(event.values[0]/7f).coerceIn(-1f,1f)
            }
        }
        val observer = LifecycleEventObserver { _,event ->
            if (event == Lifecycle.Event.ON_RESUME && enabled && sensor != null)
                manager?.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI)
            if (event == Lifecycle.Event.ON_PAUSE) manager?.unregisterListener(listener)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); manager?.unregisterListener(listener) }
    }
    return x
}

@Composable
internal fun CardStudio(name: String, kind: com.jianzhang.core.model.AccountKind, spec: List<String>, close: () -> Unit, save: (String) -> Unit) {
    var finish by remember { mutableIntStateOf(spec.firstOrNull()?.toIntOrNull()?.coerceIn(0,8) ?: 0) }
    var last by remember { mutableStateOf(spec.getOrNull(1).orEmpty()) }
    var pattern by remember { mutableStateOf(spec.getOrNull(2) ?: "波纹") }
    var serif by remember { mutableStateOf(spec.getOrNull(3) == "1") }
    var opacity by remember { mutableFloatStateOf(spec.getOrNull(4)?.toIntOrNull()?.coerceIn(0,70)?.div(100f) ?: .36f) }
    var photo by remember {mutableStateOf(spec.getOrNull(5).orEmpty())}
    var chip by remember {mutableStateOf(spec.getOrNull(6)!="0")}
    var reflection by remember {mutableFloatStateOf(spec.getOrNull(7)?.toIntOrNull()?.coerceIn(0,100)?.div(100f) ?: .25f)}
    var rounded by remember {mutableFloatStateOf(spec.getOrNull(8)?.toIntOrNull()?.coerceIn(6,32)?.toFloat() ?: 18f)}
    var source by remember {mutableStateOf<android.graphics.Bitmap?>(null)}
    var zoom by remember {mutableFloatStateOf(1f)}
    var x by remember {mutableFloatStateOf(.5f)}
    var y by remember {mutableFloatStateOf(.5f)}
    val crop=remember(source,zoom,x,y){source?.let{cropCard(it,zoom,x,y)}}
    var busy by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    val pick=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()){ uri ->
        if(uri!=null) scope.launch {
            busy=true;error=false
            try {source=withContext(Dispatchers.IO){photoSource(context,uri)};zoom=1f;x=.5f;y=.5f}
            catch(e:CancellationException){throw e}
            catch(_:Exception){error=true}
            finally {busy=false}
        }
    }
    AlertDialog(onDismissRequest = close, title = { Text("卡面工作室") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val paper = Jz.colors == PaperColors
            val silver = finish == 0 && Jz.colors.isDark && kind.name == "BANK" && pattern in listOf("波纹","拉丝")
            val ink = if(silver) Color(0xFF081327) else Color.White
            val brand=walletBrand(name)
            val base = if(finish!=0) pigments[finish] else when {
                brand!=null && !paper && !Jz.colors.isDark -> brand.color
                kind.name=="BANK" -> if(paper) Color(0xFF234934) else if(Jz.colors.isDark) Color(0xFF34455F) else Color(0xFFBE183E)
                kind.name=="WECHAT" -> if(paper) Color(0xFF4B5523) else Color(0xFF00644D)
                kind.name=="ALIPAY" -> if(paper) Color(0xFF394A68) else Color(0xFF154AB3)
                paper -> Color(0xFF754929)
                kind.name=="CREDIT" -> Color(0xFF34323E)
                kind.name=="CASH" -> Color(0xFF965117)
                else -> Color(0xFF43377F)
            }
            Box(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(rounded.dp)).finish(base,paper,silver,true,pattern)) {
                if(crop==null) CardPhoto(photo,opacity,Modifier.matchParentSize()) else
                    Image(crop.asImageBitmap(),null,Modifier.matchParentSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop,alpha=opacity)
                Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Color.Transparent,Color.White.copy(reflection*.55f),Color.Transparent))))
                Column(Modifier.padding(20.dp)) {
                Text(name,color = ink, fontFamily = if (serif || paper) androidx.compose.ui.text.font.FontFamily.Serif else Jz.fontFamily)
                Spacer(Modifier.height(42.dp))
                Text("••••  $last",color = ink)
            }
            }
            if(crop!=null) {
                Text("在下方拖动取景，双指或滑杆缩放")
                Image(crop.asImageBitmap(),"裁剪预览",Modifier.fillMaxWidth().aspectRatio(2f).pointerInput(source) {
                    detectTransformGestures {_,pan,scale,_->
                        zoom=(zoom*scale).coerceIn(1f,4f)
                        x=(x-pan.x/size.width.coerceAtLeast(1)).coerceIn(0f,1f)
                        y=(y-pan.y/size.height.coerceAtLeast(1)).coerceIn(0f,1f)
                    }
                })
                Slider(zoom,{zoom=it},valueRange=1f..4f)
                TextButton({zoom=1f;x=.5f;y=.5f}){Text("重置取景")}
            }
            Row {
                TextButton({pick.launch("image/*")},enabled=!busy){Text(if(busy) "处理图片…" else "选择照片")}
                if(photo.isNotBlank() || crop!=null) TextButton({photo="";source=null}){Text("移除照片")}
            }
            if(error) Text("无法读取图片",color=Jz.colors.expense)
            if(photo.isNotEmpty() || crop!=null) {
                Text("卡面叠图 · 不透明度 ${(opacity*100).toInt()}% · 图片随备份导出")
                Slider(value=opacity,onValueChange={opacity=it},valueRange=0f..0.7f)
            }
            Text("高光强度  ${(reflection*100).toInt()}%")
            Slider(value=reflection,onValueChange={reflection=it})
            Text("圆角  ${rounded.toInt()} dp")
            Slider(value=rounded,onValueChange={rounded=it},valueRange=6f..32f)
            FilterChip(chip,{chip=!chip},{Text("显示芯片")})
            finishes.indices.chunked(3).forEach { line ->
                Row { line.forEach { i -> TextButton(onClick = { finish = i },modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp)) { Text((if (finish == i) "✓" else "") + finishes[i]) } } }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                listOf("波纹","拉丝","纯色","黑金","珠光","磨砂").forEach { p -> FilterChip(pattern == p,{ pattern = p },{ Text(p) }) }
            }
            OutlinedTextField(last,{ last = it.filter(Char::isDigit).take(4) },label={ Text("仅显示尾号（可空）") })
            FilterChip(serif,{ serif = !serif },{ Text("衬线标题") })
        }
    }, confirmButton = { TextButton(enabled=!busy,onClick = { scope.launch {
        busy=true
        try {
            val data=if(crop==null) photo else withContext(Dispatchers.Default){photoData(crop)}
            save(listOf(finish,last,pattern,if(serif)1 else 0,(opacity*100).toInt(),data,if(chip)1 else 0,(reflection*100).toInt(),rounded.toInt()).joinToString("|"))
        } catch(e:CancellationException){throw e}
        catch(_:Exception){error=true} finally {busy=false}
    } }) { Text("保存卡面") } },
        dismissButton = { TextButton(onClick = close) { Text("取消") } })
}
