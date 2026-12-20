package com.lumixmonitor.ui

import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumixmonitor.MonitorViewModel
import com.lumixmonitor.SettingKind
import com.lumixmonitor.lumix.RemoteSetting
import kotlinx.coroutines.*

private val RemoteAccent=Color(0xFFB4E4CC)
private val RemoteQuiet=Color(0xFF9CA9B5)

internal fun clockText(seconds:Long?):String = seconds?.let { "%02d:%02d:%02d".format(it/3600,it/60%60,it%60) } ?: "—"

@Composable
internal fun RemoteCameraPanel(vm:MonitorViewModel,openSetting:(SettingKind)->Unit){
    val r=vm.remoteControl;val t=r.telemetry
    var section by remember{mutableStateOf("Focus")}
    var selected by remember{mutableStateOf<Int?>(null)}
    val context=LocalContext.current
    Text(if(vm.isDemo)"DEMO · camera idle" else vm.cameraModel ?: "GH5",color=RemoteAccent,fontSize=12.sp)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        listOf("Focus","Status","WB","Profile","Video","Preview","Originals").forEach { name ->
            Box(Modifier.height(48.dp).background(if(name==section)RemoteAccent else Color(0xFF252E36),RoundedCornerShape(5.dp))
                    .clickable{section=name;selected=null}.padding(horizontal=12.dp),contentAlignment=Alignment.Center){Text(name,color=if(name==section)Color.Black else RemoteQuiet,fontSize=13.sp)}
        }
    }
    when(section){
        "Focus" -> {
            RemoteButton(if(vm.cameraFocusAssist)"Turn off GH5 MF Assist" else if(vm.selectingAssist)"Cancel area selection" else "Turn on GH5 MF Assist",!vm.focusAssistPending){vm.toggleFocusAssist()}
            Text("The camera magnifies the selected area before sending the USB preview.",color=RemoteQuiet,fontSize=11.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                AssistScaleButton("−1×",vm.cameraFocusAssist){r.stepAssist(false)}
                AssistScaleButton("+1×",vm.cameraFocusAssist){r.stepAssist(true)}
            }
            Text("Each step changes magnification by 1×. Press and hold to repeat.",color=RemoteQuiet,fontSize=11.sp)
            if(vm.cameraFocusAssist || vm.selectingAssist){
                AssistNavigator(r,vm.previewQuarterTurns,Modifier.fillMaxWidth())
                Text("The phone remembers the area and restores it the next time you enable MF Assist. The marker shows the last position set from the phone. Changes made on the GH5 are not tracked.",color=RemoteQuiet,fontSize=11.sp)
            }
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(r.touchAf,{r.toggleTouchAf()});Text("Touch AF",color=Color.White,fontSize=12.sp)}
            Text("Tap the full preview to select a 1-Area point and start AF. Set AF or MF mode on the camera.",color=RemoteQuiet,fontSize=11.sp)
            RemoteButton("Focus mode: ${vm.settings.afMode}"){openSetting(SettingKind.AF_MODE)}
            RemoteButton("AF area: ${vm.settings.afZone}"){openSetting(SettingKind.AF_ZONE)}
            RemoteButton("Autofocus"){vm.autoFocus()}
            Text(t.afText,color=RemoteAccent,fontSize=12.sp)
            var fast by remember{mutableStateOf(false)}
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(fast,{fast=it});Text("Fast MF steps",color=RemoteQuiet,fontSize=12.sp)}
            Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                FocusHold("Focus nearer",Modifier.weight(1f),{r.stopFocus()}){r.driveFocus(false,if(fast)2 else 1)}
                FocusHold("Focus farther",Modifier.weight(1f),{r.stopFocus()}){r.driveFocus(true,if(fast)2 else 1)}
            }
            Text("Press and hold to keep moving focus.",color=RemoteQuiet,fontSize=11.sp)
        }
        "Status" -> {
            val fresh=SystemClock.elapsedRealtime()-t.observedAtMs<4500
            Text(if(fresh)t.statusText else "Waiting for camera data",color=if(t.recording==true && fresh)Color(0xFFFF7777) else RemoteAccent,fontSize=17.sp)
            Text("Recorded: ${clockText(t.elapsedSeconds)}\nVideo time remaining: ${clockText(t.remainingSeconds)}\nPhotos remaining: ${t.remainingImages ?: "—"}\nBattery: ${t.battery?.let{"$it%"} ?: "—"}",color=Color.White,fontSize=12.sp)
            Text("${vm.observedSettings.iso} ISO · ${vm.observedSettings.shutter} · ${vm.observedSettings.aperture}",color=RemoteAccent,fontSize=12.sp)
            Text("GH5 exposure meter: ${t.meterThirds?.let{String.format("%+.1f EV",it/3f)} ?: "—"}\n${t.afText}",color=RemoteQuiet,fontSize=12.sp)
            t.focalLength?.let{Text("Focal length: ${it/10f} mm",color=RemoteQuiet,fontSize=12.sp)}
            RemoteButton(if(t.recording==true)"Stop recording (GH5 shutter)" else "Release GH5 shutter",!vm.capturePending){vm.shutter()}
            Text("The shutter takes a photo or starts video recording, depending on the GH5 mode.",color=RemoteQuiet,fontSize=11.sp)
            RemoteButton("Start recording on GH5",t.recording!=true){vm.movie(true)}
            RemoteButton("Stop recording on GH5",t.recording!=false){vm.movie(false)}
            Text(vm.recordCommand,color=RemoteQuiet,fontSize=11.sp)
            RemoteButton("AF/AE Lock GH5"){r.aeLock(true)}
            RemoteButton("Release AF/AE Lock"){r.aeLock(false)}
            Text("Behavior depends on the GH5 mode and AF/AE LOCK setting. ${if(t.aeLocked==true)"AE lock confirmed." else "AE lock unconfirmed."}",color=RemoteQuiet,fontSize=11.sp)
        }
        "Originals" -> {
            if(r.filesChanged)Text("A new file appeared on the card. Refresh the list.",color=RemoteAccent,fontSize=11.sp)
            Text("Download full JPEG or RW2 files from the camera card. The JPEG button on the main screen saves the USB preview.",color=RemoteQuiet,fontSize=11.sp)
            RemoteButton(if(r.filesLoading)"Reading card…" else "Refresh card files",!r.filesLoading && !r.transferBusy){r.refreshFiles()}
            if(r.transferText.isNotBlank())Text(r.transferText,color=RemoteAccent,fontSize=12.sp)
            r.downloadedUri?.let { uri -> RemoteButton("Open saved original"){
                runCatching{context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,r.downloadedMime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))}
                    .onFailure{android.widget.Toast.makeText(context,"File saved. No installed app can open this format.",android.widget.Toast.LENGTH_LONG).show()}
            } }
            r.files.forEach { item ->
                Column(Modifier.fillMaxWidth().border(1.dp,RemoteQuiet.copy(alpha=.2f),RoundedCornerShape(5.dp)).padding(7.dp)){
                    Text(item.name,color=Color.White,fontSize=12.sp)
                    Text("${item.width}×${item.height} · ${String.format("%.1f",item.bytes/1048576f)} MiB",color=RemoteQuiet,fontSize=10.sp)
                    RemoteButton("Download ${item.name}",!r.transferBusy){r.download(item)}
                }
            }
        }
        else -> {
            if(section=="WB"){
                RemoteButton("Choose white balance mode"){openSetting(SettingKind.WHITE_BALANCE)}
                RemoteButton("Switch to K1 color temperature"){vm.setWhiteBalance(0x8010)}
                Text("Ranges depend on white balance mode. Select a K mode to set color temperature.",color=RemoteQuiet,fontSize=11.sp)
            }
            if(section=="Profile")RemoteButton("Choose Photo Style"){openSetting(SettingKind.PHOTO_STYLE)}
            if(section=="Video")Text("This setting controls card recording quality. Adjust USB preview quality separately.",color=RemoteQuiet,fontSize=11.sp)
            if(section=="Preview")Text("This setting applies on the camera. Open Display to adjust the phone preview.",color=RemoteQuiet,fontSize=11.sp)
            RemoteSetting.all.filter{it.section==section}.forEach { setting ->
                val property=r.properties[setting.code];val values=r.choices(setting)
                RemoteButton("${setting.label}: ${property?.let{setting.text(it.current)} ?: "—"}",values.isNotEmpty()) {selected=if(selected==setting.code)null else setting.code}
                if(values.isEmpty())Text("No values available in the current GH5 mode",color=RemoteQuiet,fontSize=10.sp)
                if(property?.verifiedGh5Range==true)Text("Range −9…+9 verified on GH5",color=RemoteQuiet,fontSize=10.sp)
                if(selected==setting.code && values.isNotEmpty())key(setting.code,values.map{it.first}){
                    DiscreteSettingWheel(setting.label,values,property?.current,section=="Video"){r.set(setting,it)}
                }
            }
            if(section=="Profile"){
                RemoteButton("Photo aspect ratio"){openSetting(SettingKind.ASPECT)}
                RemoteButton("Photo format / quality"){openSetting(SettingKind.QUALITY)}
            }
            RemoteButton("Refresh available settings"){r.requestRefresh()}
        }
    }
    if(r.feedback.isNotEmpty())Text(r.feedback,color=RemoteQuiet,fontSize=11.sp)
}

@Composable
private fun RemoteButton(text:String,enabled:Boolean=true,action:()->Unit){
    OutlinedButton(onClick=action,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=10.dp,vertical=7.dp)){Text(text,fontSize=14.sp)}
}
@Composable
private fun AssistScaleButton(label:String,enabled:Boolean,action:()->Unit){
    Box(Modifier.width(92.dp).height(48.dp).background(Color(0xFF293139),RoundedCornerShape(5.dp))
        .semantics{contentDescription="MF Assist zoom $label"}.repeatPress(enabled,action),contentAlignment=Alignment.Center){
        Text(label,color=if(enabled)RemoteAccent else RemoteQuiet,fontSize=18.sp)
    }
}
@Composable
private fun FocusHold(label:String,modifier:Modifier,stop:()->Unit,step:()->Unit){
    val currentStep by rememberUpdatedState(step)
    val currentStop by rememberUpdatedState(stop)
    Box(modifier.height(48.dp).background(Color(0xFF293139),RoundedCornerShape(5.dp)).semantics{contentDescription=label}
        .pointerInput(Unit){detectTapGestures(onPress={
            coroutineScope{val repeat=launch{while(isActive){currentStep();delay(180)}};try{tryAwaitRelease()}finally{repeat.cancel();currentStop()}}
        })},contentAlignment=Alignment.Center){Text(label,color=Color.White,fontSize=12.sp)}
}
