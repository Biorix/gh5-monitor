package com.lumixmonitor.ui

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lumixmonitor.MonitorTools
import com.lumixmonitor.MonitorViewModel
import com.lumixmonitor.SettingKind
import com.lumixmonitor.monitor.MonitorGlView
import com.lumixmonitor.monitor.Scopes
import com.lumixmonitor.monitor.ImageGeometry
import com.lumixmonitor.monitor.ScopeRaster
import com.lumixmonitor.monitor.DisplayCalibration
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sqrt

private val Panel=Color(0xFF14191E)
private val Accent=Color(0xFFB4E4CC)
private val Quiet=Color(0xFF9CA9B5)

/** Permanent controls live outside the fitted camera image. */
@Composable
fun FieldMonitor(vm:MonitorViewModel){
    ProvideTextStyle(MaterialTheme.typography.bodySmall.copy(fontSize=12.sp,lineHeight=16.sp)){
        FieldMonitorBody(vm)
    }
}

@Composable
private fun FieldMonitorBody(vm:MonitorViewModel){
    var menu by remember{mutableStateOf<String?>(null)}
    var selectedSetting by remember{mutableStateOf<SettingKind?>(null)}
    var quality by remember{mutableStateOf(false)}
    var clean by remember{mutableStateOf(false)}
    var cleanHint by remember{mutableStateOf(false)}
    BackHandler(enabled=clean || menu!=null || vm.selectingAssist){clean=false;menu=null;vm.cancelAssistSelection()}
    LaunchedEffect(clean){cleanHint=clean;if(clean){delay(3000);cleanHint=false}}
    val tools=vm.tools
    val frame=vm.displayFrame
    val context=LocalContext.current
    val window=(context as? Activity)?.window
    DisposableEffect(window){
        val previous=window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose{window?.attributes=window?.attributes?.apply{screenBrightness=previous}}
    }
    LaunchedEffect(vm.screenBrightness){window?.attributes=window?.attributes?.apply{screenBrightness=vm.screenBrightness}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)vm.loadLut(uri)}
    val scopeVisible=tools.showHistogram || tools.showWaveform || tools.showVectorscope
    fun openSetting(kind:SettingKind){selectedSetting=kind;menu="value"}

    @Composable fun QuickTools(horizontal:Boolean,cellWidth:Dp,cellHeight:Dp=58.dp){
        Rail("Peaking","PK",tools.focusPeaking,horizontal=horizontal,cellWidth=cellWidth,cellHeight=cellHeight){vm.updateTools{it.copy(focusPeaking=!it.focusPeaking)}}
        Rail("Zebra","Z",tools.zebra,horizontal=horizontal,cellWidth=cellWidth,cellHeight=cellHeight){vm.updateTools{it.copy(zebra=!it.zebra)}}
        Rail("Thirds","▦",tools.showThirds,horizontal=horizontal,cellWidth=cellWidth,cellHeight=cellHeight){vm.updateTools{it.copy(showThirds=!it.showThirds)}}
    }
    @Composable fun Setting(kind:SettingKind,label:String,value:String,horizontal:Boolean=false,width:Dp=80.dp,height:Dp=60.dp){
        Rail(label,value,horizontal=horizontal,cellWidth=width,cellHeight=height){openSetting(kind)}
    }
    val preview: @Composable ()->Unit = {
        Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
            if(frame==null)Text("Waiting for a frame…",color=Quiet) else CameraViewport(vm,frame,allowTouchAf=!clean,onTap={if(clean)clean=false},onLongPress={clean=!clean;menu=null})
            if((vm.cameraFocusAssist || vm.selectingAssist) && !clean && !vm.isDemo)AssistNavigator(vm.remoteControl,vm.previewQuarterTurns,Modifier.align(Alignment.BottomEnd).padding(6.dp).width(164.dp),showScale=true,scaleEnabled=vm.cameraFocusAssist)
        }
    }
    val assistLabel=if(vm.focusAssistPending)"…" else if(vm.selectingAssist)"◎" else "MF"
    val t=vm.remoteControl.telemetry
    val actualRec=t.recording==true && android.os.SystemClock.elapsedRealtime()-t.observedAtMs<4500
    val connectionLabel=if(actualRec)"● REC" else if(vm.proxyRecording)"● MP4" else if(vm.isDemo)"DEMO" else "USB"
    val fps=Regex("([0-9.]+) FPS").find(vm.performanceText)?.groupValues?.get(1)?.let{"$it fps"} ?: "—"
    val cameraStatus=((t.battery ?: vm.cameraBattery)?.let{"GH5 $it%"} ?: "GH5 —")+if(vm.neutralPreview)" · USB without LUT" else if(vm.displayCalibration.isAdjusted)" · V" else ""
    var captureNotice by remember{mutableStateOf(false)}
    LaunchedEffect(vm.captureFeedback){captureNotice=vm.captureFeedback.isNotEmpty();if(captureNotice){delay(4000);captureNotice=false}}

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.displayCutout).pointerInput(clean){if(clean)detectTapGestures(onTap={clean=false})}){
        val portrait=maxHeight>maxWidth
        val controlsWidth=maxWidth
        val railCellHeight=((maxHeight-88.dp)/6).coerceAtMost(64.dp)
        if(clean)preview()
        else if(portrait){
            Column(Modifier.fillMaxSize()){
                Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal=6.dp),verticalAlignment=Alignment.CenterVertically){
                    Rail("Menu","≡",active=menu!=null,horizontal=true,cellWidth=64.dp){menu=if(menu==null)"tools" else null}
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                        Text("$connectionLabel · $fps",color=Accent,fontSize=12.sp)
                        Text(cameraStatus,color=Quiet,fontSize=10.sp)
                    }
                    Rail("Clean","↔",horizontal=true,cellWidth=64.dp){clean=true;menu=null}
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){QuickTools(true,controlsWidth/3,54.dp)}
                Box(Modifier.weight(1f).fillMaxWidth()){preview()}
                if(scopeVisible)ScopePanel(vm.scopes,vm.scopeRaster,tools,Modifier.fillMaxWidth().height(156.dp),horizontal=true)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Setting(SettingKind.ISO,"ISO",vm.observedSettings.iso,true,controlsWidth/5)
                    Setting(SettingKind.SHUTTER,"Shutter",vm.observedSettings.shutter,true,controlsWidth/5)
                    Setting(SettingKind.APERTURE,"Aperture",vm.observedSettings.aperture,true,controlsWidth/5)
                    Setting(SettingKind.WHITE_BALANCE,"WB",compactWb(vm.settings.whiteBalance),true,controlsWidth/5)
                    Setting(SettingKind.EXPOSURE,"EV",vm.settings.exposureComp,true,controlsWidth/5)
                }
                Row(Modifier.fillMaxWidth().height(88.dp).padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Rail("GH5 MF Assist",assistLabel,vm.cameraFocusAssist,horizontal=true,cellWidth=88.dp,enabled=!vm.focusAssistPending){vm.toggleFocusAssist()}}
                    ShutterButton(vm,Modifier.width(88.dp))
                    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Rail("Focus","AF",horizontal=true,cellWidth=88.dp){vm.autoFocus()}}
                }
            }
        }else{
            Row(Modifier.fillMaxSize()){
                val cellHeight=railCellHeight
                Column(Modifier.width(72.dp).fillMaxHeight().padding(horizontal=5.dp,vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Rail("Menu","≡",active=menu!=null){menu=if(menu==null)"tools" else null}
                    Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.SpaceEvenly){
                        QuickTools(false,62.dp,cellHeight)
                        Rail("Focus","AF",cellHeight=cellHeight){vm.autoFocus()}
                    }
                    Rail("Clean","↔"){clean=true;menu=null}
                    Text(connectionLabel,color=if(vm.isDemo)Color(0xFFFFCC80) else Accent,fontSize=10.sp)
                    Text(fps,color=Quiet,fontSize=8.sp)
                    Text(cameraStatus,color=Quiet,fontSize=8.sp,maxLines=1)
                }
                Box(Modifier.weight(1f).fillMaxHeight()){preview()}
                if(scopeVisible)ScopePanel(vm.scopes,vm.scopeRaster,tools,Modifier.width(156.dp).fillMaxHeight())
                Column(Modifier.width(84.dp).fillMaxHeight().padding(horizontal=4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.SpaceEvenly){
                        Setting(SettingKind.ISO,"ISO",vm.observedSettings.iso,height=cellHeight)
                        Setting(SettingKind.SHUTTER,"Shutter",vm.observedSettings.shutter,height=cellHeight)
                        Setting(SettingKind.APERTURE,"Aperture",vm.observedSettings.aperture,height=cellHeight)
                    }
                    ShutterButton(vm,Modifier.fillMaxWidth())
                    Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.SpaceEvenly){
                        Setting(SettingKind.WHITE_BALANCE,"WB",compactWb(vm.settings.whiteBalance),height=cellHeight)
                        Setting(SettingKind.EXPOSURE,"EV",vm.settings.exposureComp,height=cellHeight)
                        Rail("GH5 MF Assist",assistLabel,vm.cameraFocusAssist,enabled=!vm.focusAssistPending,cellHeight=cellHeight){vm.toggleFocusAssist()}
                    }
                }
            }
        }
        if(captureNotice && !clean)Text(vm.captureFeedback,color=Color.White,fontSize=12.sp,modifier=Modifier.align(Alignment.TopCenter).padding(top=if(portrait)106.dp else 8.dp).background(Panel.copy(alpha=.92f),RoundedCornerShape(5.dp)).padding(9.dp))
        if(menu=="value" && selectedSetting!=null && !clean){
            Box(Modifier.fillMaxSize().clickable(interactionSource=remember{androidx.compose.foundation.interaction.MutableInteractionSource()},indication=null){menu=null})
            SettingWheelEditor(vm,selectedSetting!!,Modifier.align(Alignment.BottomCenter).widthIn(max=520.dp).fillMaxWidth(),
                chooseKind={selectedSetting=it},close={menu=null})
        }
        if(menu!=null && menu!="value" && !clean){
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.3f)).clickable{menu=null})
            val panelModifier=if(portrait)Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.8f) else Modifier.align(Alignment.CenterStart).width(360.dp).fillMaxHeight()
            Column(panelModifier.background(Panel).padding(12.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text(when(menu){"camera"->"Camera";"display"->"Display / LUT";"preview-diagnosis"->"Photo / video brightness";"connection"->"Connection / log";"value"->selectedSetting?.label ?: "Setting";else->"Tools"},color=Color.White,fontSize=16.sp,modifier=Modifier.weight(1f))
                TextButton(onClick={menu=null}){Text("×",fontSize=22.sp)}
            }
            if(menu!="value")Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                listOf("tools" to "Tools","camera" to "Camera","display" to "Display","connection" to "Connection").forEach{(key,label)->Box(Modifier.weight(1f).height(48.dp).clickable{menu=key},contentAlignment=Alignment.Center){Text(label,fontSize=13.sp,color=if(menu==key)Accent else Quiet)}}
            }
            if(menu=="tools")PageTabs(vm,Modifier.fillMaxWidth().padding(bottom=8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
                when(menu){
                    "tools"->{
                        Text("Tools from all tabs work together.",color=Quiet,fontSize=12.sp)
                        Action("Peaking + zebra + guides"){vm.updateTools{it.copy(focusPeaking=true,zebra=true,showThirds=true,showFramelines=true,falseColor=false)}}
                        if(vm.selectedPage=="frame"){
                        Toggle("Thirds",tools.showThirds){vm.updateTools{it.copy(showThirds=!it.showThirds)}}
                        Toggle("GH5 level",tools.showLevel){vm.updateTools{it.copy(showLevel=!it.showLevel)}}
                        Toggle("Center",tools.showCenterMarker){vm.updateTools{it.copy(showCenterMarker=!it.showCenterMarker)}}
                        Toggle("Frame guides",tools.showFramelines){vm.updateTools{it.copy(showFramelines=!it.showFramelines)}}
                        ChoiceRow(listOf("2.39" to 2.39f,"1.85" to 1.85f,"16:9" to 16f/9f,"9:16" to 9f/16f),tools.guideAspect){v->vm.updateTools{it.copy(guideAspect=v,showFramelines=true)}}
                        ToolSlider("Safe area",tools.safeArea,"${(tools.safeArea*100).toInt()}%",.7f..1f){v->vm.updateTools{it.copy(safeArea=v)}}
                        Action(if(vm.heldFrame==null)"Freeze frame for comparison" else "Return to live view"){vm.toggleHold()}
                        Action("Rotate preview 90° · now ${vm.previewQuarterTurns*90}°"){vm.rotatePreview()}
                        Text("Desqueeze",color=Quiet,fontSize=12.sp)
                        ChoiceRow(listOf("1×" to 1f,"1.33×" to 1.33f,"1.5×" to 1.5f,"2×" to 2f),tools.desqueeze){v->vm.updateTools{it.copy(desqueeze=v)}}
                        }
                        if(vm.selectedPage=="focus"){
                        Toggle("Peaking",tools.focusPeaking){vm.updateTools{it.copy(focusPeaking=!it.focusPeaking)}}
                        ToolSlider("Edge threshold",tools.peakingThreshold,String.format("%.2f",tools.peakingThreshold),.02f.. .3f){v->vm.updateTools{it.copy(peakingThreshold=v)}}
                        Action(if(vm.nativePixels)"1:1 pixels ✓" else "1:1 pixels"){vm.toggleNativePixels()}
                        Toggle("Touch AF",vm.remoteControl.touchAf){vm.remoteControl.toggleTouchAf()}
                        Action("GH5 autofocus"){vm.autoFocus()}
                        Action("GH5 MF Assist / select area"){menu=null;vm.toggleFocusAssist()}
                        Action("GH5 focus controls"){menu="camera"}
                        Text("Find MF steps, AF mode and area, and AF/AE lock under Camera → Focus. Use the navigator to zoom by ±1× while MF Assist is active.",color=Quiet,fontSize=12.sp)
                        }
                        if(vm.selectedPage=="expose"){
                        Toggle("Zebra",tools.zebra){vm.updateTools{it.copy(zebra=!it.zebra)}}
                        ToolSlider("JPEG zebra threshold",tools.zebraThreshold,"${(tools.zebraThreshold*100).toInt()}%",.5f..1f){v->vm.updateTools{it.copy(zebraThreshold=v)}}
                        Toggle("False color",tools.falseColor){vm.updateTools{it.copy(falseColor=!it.falseColor)}}
                        Text("JPEG: <3% purple · <10% blue · 40–50% green · 50–60% pink · 90–95% yellow · ≥95% red",color=Quiet,fontSize=11.sp)
                        Toggle("Histogram",tools.showHistogram){vm.updateTools{it.copy(showHistogram=!it.showHistogram)}}
                        Toggle("RGB histogram",tools.rgbHistogram){vm.updateTools{it.copy(rgbHistogram=!it.rgbHistogram)}}
                        Toggle("Waveform",tools.showWaveform){vm.updateTools{it.copy(showWaveform=!it.showWaveform)}}
                        Toggle("Vectorscope",tools.showVectorscope){vm.updateTools{it.copy(showVectorscope=!it.showVectorscope)}}
                        Toggle("LUT",tools.lutEnabled){if(vm.viewingLut==null)menu="display" else vm.updateTools{it.copy(lutEnabled=!it.lutEnabled)}}
                        Action("Configure LUT and display"){menu="display"}
                        }
                        Action("Reset zoom"){if(vm.nativePixels)vm.toggleNativePixels();vm.setTransform(1f)}
                        Text("Pinch to zoom, drag to pan, and double-tap to switch between 2× and 1×. Press and hold to hide or restore controls. Monitoring tools measure the JPEG before the LUT is applied.",color=Quiet,fontSize=11.sp)
                    }
                    "camera"->{RemoteCameraPanel(vm,::openSetting)}
                    "preview-diagnosis"->{PreviewDiagnosisPanel(vm)}
                    "display"->{
                        Action("Compare photo and video brightness"){menu="preview-diagnosis"}
                        Text("Phone display brightness",color=Quiet,fontSize=12.sp)
                        Slider(value=if(vm.screenBrightness<0f).5f else vm.screenBrightness,onValueChange={vm.setBrightness(it)},valueRange=.05f..1f)
                        Action("Use system brightness"){vm.setBrightness(-1f)}
                        val calibration=vm.displayCalibration
                        Text("Preview calibration",fontSize=13.sp,color=Color.White)
                        Toggle("Preview correction",calibration.enabled){vm.updateDisplayCalibration(calibration.copy(enabled=!calibration.enabled))}
                        ToolSlider("Preview EV",calibration.ev,String.format("%+.2f EV",calibration.ev),-3f..3f){vm.updateDisplayCalibration(calibration.copy(enabled=true,ev=it))}
                        ToolSlider("Gamma",calibration.gamma,String.format("%.2f",calibration.gamma),.5f..2f){vm.updateDisplayCalibration(calibration.copy(enabled=true,gamma=it))}
                        ToolSlider("Contrast",calibration.contrast,String.format("%.2f",calibration.contrast),.5f..1.5f){vm.updateDisplayCalibration(calibration.copy(enabled=true,contrast=it))}
                        Action("Reset calibration"){vm.updateDisplayCalibration(DisplayCalibration())}
                        Text("V indicates preview correction. It only affects the phone display. Zebra and scopes analyze the original USB preview. To compare modes, use manual exposure with fixed ISO and white balance, enable Constant Preview, and disable Live View Boost. Camera auto gain still applies.",fontSize=11.sp,color=Quiet)
                        Text("LUT: ${vm.viewingLut?.title ?: "none loaded"}",fontSize=12.sp,color=Color.White)
                        Action("Open 3D .cube LUT"){picker.launch(arrayOf("*/*"))}
                        if(vm.viewingLut!=null)Action("Remove loaded LUT"){vm.clearLut()}
                        Toggle("Apply LUT",tools.lutEnabled){vm.updateTools{it.copy(lutEnabled=!it.lutEnabled)}}
                        ToolSlider("LUT strength",tools.lutAmount,"${(tools.lutAmount*100).toInt()}%",0f..1f){v->vm.updateTools{it.copy(lutAmount=v)}}
                        Text("The LUT affects the display only. JPEG saves and measurements use the unmodified preview. SDR LUTs from size 2 to 64 are supported, with output clamped to 0–1. Apply a V-Log conversion only to a matching preview.",fontSize=11.sp,color=Quiet)
                        Action(if(vm.heldFrame==null)"Freeze frame for comparison" else "Return to live view"){vm.toggleHold()}
                        Action("Save original JPEG preview"){vm.savePreview()}
                        Action(if(vm.proxyRecording)"Stop MP4 preview recording" else "Record MP4 preview to phone"){if(vm.proxyRecording)vm.stopProxy() else vm.startProxy()}
                        if(vm.proxyStatus.isNotEmpty())Text(vm.proxyStatus,color=Accent,fontSize=11.sp)
                        Text("The MP4 uses original USB frames, with no LUT, controls, or audio. GH5 SD card recording is controlled separately.",fontSize=11.sp,color=Quiet)
                    }
                    "connection"->{
                        Text(vm.statusText,color=Accent,fontSize=12.sp)
                        Text(vm.performanceText,color=Quiet,fontSize=11.sp)
                        Text("Frames: ${vm.frameCount}\nJPEG: ${vm.actualFrameSize ?: "—"}\nFPS measures the rate of the USB preview.",fontSize=11.sp,color=Quiet)
                        Action("USB preview quality"){quality=true}
                        Action("Refresh log"){vm.refreshDiagnostics()}
                        Action("Test live view modes"){if(!vm.isDemo)vm.probeLiveview()}
                        Action("List GH5 setting values"){if(!vm.isDemo)vm.logAllowedValues()}
                        Action("AF diagnostics"){if(!vm.isDemo)vm.dumpAfStructure()}
                        Action("Reconnect GH5"){vm.reconnect();menu=null}
                        Action("Demo without camera"){vm.startDemo();menu=null}
                        Action("Disconnect / exit demo"){vm.disconnect()}
                        vm.diagnostics.takeLast(45).forEach{Text(it,color=Quiet,fontSize=9.sp,fontFamily=FontFamily.Monospace)}
                    }

                }
            }
            Text(vm.statusText,color=Quiet,fontSize=10.sp,maxLines=3,modifier=Modifier.padding(top=8.dp))
        }
    }
    if(clean && cleanHint)Text("Tap the screen or press Back to show controls",color=Color.White,fontSize=12.sp,modifier=Modifier.align(Alignment.BottomCenter).padding(14.dp).background(Panel.copy(alpha=.85f),RoundedCornerShape(5.dp)).clickable{clean=false}.padding(10.dp))
    }
    if(quality)QualityDialog(vm){quality=false}
    vm.probeReport?.let{report->AlertDialog(onDismissRequest={vm.clearProbeReport()},title={Text("Live view test")},text={Text(report,modifier=Modifier.verticalScroll(rememberScrollState()),fontSize=11.sp)},confirmButton={TextButton(onClick={vm.clearProbeReport()}){Text("Close")}})}
}

@Composable
private fun Rail(label:String,value:String,active:Boolean?=null,horizontal:Boolean=false,enabled:Boolean=true,cellWidth:Dp=76.dp,repeatable:Boolean=false,cellHeight:Dp=58.dp,onClick:()->Unit){
    val selected=active==true
    val action=if(repeatable)Modifier.repeatPress(enabled,onClick) else if(active==null)Modifier.clickable(enabled=enabled,role=Role.Button,onClick=onClick) else Modifier.toggleable(value=active,enabled=enabled,role=Role.Checkbox,onValueChange={onClick()})
    Column(Modifier.then(if(horizontal)Modifier.width(cellWidth) else Modifier.fillMaxWidth()).height(cellHeight).padding(vertical=3.dp).background(if(selected)Accent.copy(alpha=.17f) else Color.Transparent,RoundedCornerShape(7.dp)).semantics(mergeDescendants=true){contentDescription="$label $value"}.then(action),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Text(value,color=if(selected)Accent else if(enabled)Color.White else Quiet,fontSize=if(value.length>8)13.sp else 19.sp,lineHeight=24.sp,fontWeight=FontWeight.Medium,maxLines=1)
        Text(label,color=if(selected)Accent else Quiet,fontSize=11.sp,lineHeight=14.sp,maxLines=1)
    }
}

@Composable
private fun ShutterButton(vm:MonitorViewModel,modifier:Modifier){
    val enabled=!vm.capturePending
    val t=vm.remoteControl.telemetry
    val recording=t.recording==true && android.os.SystemClock.elapsedRealtime()-t.observedAtMs<4500
    Box(modifier.height(88.dp).semantics(mergeDescendants=true){contentDescription=if(recording)"Stop GH5 recording" else "Shutter ${if(enabled)"●" else "…"}"}
        .clickable(enabled=enabled,role=Role.Button){vm.shutter()},contentAlignment=Alignment.Center){
        Canvas(Modifier.size(62.dp)){
            val c=if(!enabled)Quiet else if(recording)Color(0xFFFF6666) else Accent
            drawCircle(c,radius=size.minDimension/2-2.dp.toPx(),style=Stroke(2.dp.toPx()))
            if(recording){val edge=size.minDimension*.4f;drawRoundRect(c,Offset((size.width-edge)/2,(size.height-edge)/2),Size(edge,edge),androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))}
            else drawCircle(c,radius=size.minDimension/2-7.dp.toPx())
        }
        if(!enabled || recording)Text(if(!enabled)"Capturing…" else "Stop",color=if(enabled)Color.White else Quiet,fontSize=11.sp,modifier=Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun PageTabs(vm:MonitorViewModel,modifier:Modifier){
    Row(modifier.height(48.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
        listOf("frame" to "Framing","focus" to "Focus","expose" to "Exposure").forEach{(key,label)->
            Box(Modifier.weight(1f).fillMaxHeight().background(if(vm.selectedPage==key)Accent else Color.Transparent,RoundedCornerShape(5.dp)).semantics(mergeDescendants=true){contentDescription=when(key){"frame"->"Framing tab";"focus"->"Focus tab";else->"Exposure tab"}}.selectable(selected=vm.selectedPage==key,role=Role.Tab,onClick={vm.selectPage(key)}),contentAlignment=Alignment.Center){Text(label,color=if(vm.selectedPage==key)Color.Black else Quiet,fontSize=12.sp)}
        }
    }
}

@Composable
private fun Action(label:String,action:()->Unit){OutlinedButton(onClick=action,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=10.dp,vertical=7.dp)){Text(label,fontSize=14.sp)}}
@Composable
private fun Toggle(label:String,value:Boolean,action:()->Unit){Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(onClick=action),verticalAlignment=Alignment.CenterVertically){Text(label,color=Color.White,fontSize=14.sp,modifier=Modifier.weight(1f));Switch(checked=value,onCheckedChange={action()})}}
@Composable
private fun ToolSlider(label:String,value:Float,formatted:String,range:ClosedFloatingPointRange<Float>,change:(Float)->Unit){Column{Text("$label · $formatted",color=Quiet,fontSize=11.sp);Slider(value=value.coerceIn(range.start,range.endInclusive),onValueChange=change,valueRange=range,modifier=Modifier.semantics{contentDescription=label})}}
@Composable
private fun ChoiceRow(items:List<Pair<String,Float>>,selected:Float,choose:(Float)->Unit){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){items.forEach{(text,value)->Box(Modifier.weight(1f).height(36.dp).background(if(abs(value-selected)<.01f)Accent else Color(0xFF293139),RoundedCornerShape(4.dp)).clickable{choose(value)},contentAlignment=Alignment.Center){Text(text,color=if(abs(value-selected)<.01f)Color.Black else Color.White,fontSize=11.sp)}}}}

@Composable
private fun CameraViewport(vm:MonitorViewModel,bitmap:Bitmap,allowTouchAf:Boolean,onTap:()->Unit,onLongPress:()->Unit){
    val tools=vm.tools
    val latestTap by rememberUpdatedState(onTap)
    val touchAfAllowed by rememberUpdatedState(allowTouchAf)
    val latestLongPress by rememberUpdatedState(onLongPress)
    var bounds by remember{mutableStateOf(IntSize(1,1))}
    val density=LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
        val fit=with(density){ImageGeometry.fit(maxWidth.toPx().coerceAtLeast(1f),maxHeight.toPx().coerceAtLeast(1f),bitmap.width,bitmap.height,tools.desqueeze,vm.nativePixels,vm.previewQuarterTurns)}
        val width=with(density){fit.width.toDp()};val height=with(density){fit.height.toDp()}
        Box(Modifier.size(width,height).onSizeChanged{bounds=it}
            .pointerInput(Unit){detectTapGestures(onTap={p->
                if(touchAfAllowed && vm.selectingAssist){
                    val point=ImageGeometry.sensorPoint(p.x/bounds.width.coerceAtLeast(1),p.y/bounds.height.coerceAtLeast(1),vm.previewQuarterTurns)
                    vm.startFocusAssistAt((point.first*1000).toInt(),(point.second*1000).toInt())
                }else if(touchAfAllowed && vm.remoteControl.touchAf && !vm.cameraFocusAssist && vm.heldFrame==null && !vm.nativePixels && vm.viewTransform.zoom<=1f){
                    val point=ImageGeometry.sensorPoint(p.x/bounds.width.coerceAtLeast(1),p.y/bounds.height.coerceAtLeast(1),vm.previewQuarterTurns)
                    vm.remoteControl.point(point.first,point.second)
                }else latestTap()
            },onLongPress={latestLongPress()},onDoubleTap={if(vm.nativePixels)vm.toggleNativePixels();vm.setTransform(if(vm.viewTransform.zoom>1f)1f else 2f)})}
            .pointerInput(fit.nativeZoom){detectTransformGestures{_,pan,zoom,_->
                val old=vm.viewTransform;val z=(old.zoom*zoom).coerceIn(1f,8f)
                vm.setTransform(z,old.panX-pan.x/bounds.width/z/fit.nativeZoom,old.panY-pan.y/bounds.height/z/fit.nativeZoom,fit.nativeZoom)
            }}){
            AndroidView(factory={MonitorGlView(it)},update={it.display(bitmap,vm.previewTools,vm.viewTransform.copy(zoom=vm.viewTransform.zoom*fit.nativeZoom),vm.viewingLut,vm.previewCalibration,vm.previewQuarterTurns)},modifier=Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()){
                fun guide(a:Offset,b:Offset){drawLine(Color.Black.copy(alpha=.65f),a,b,2.dp.toPx());drawLine(Color.White.copy(alpha=.65f),a,b,.6.dp.toPx())}
                val completeFrame=vm.viewTransform.zoom<=1f && fit.nativeZoom<=1f
                if(completeFrame && !vm.cameraFocusAssist)vm.remoteControl.focusTarget?.let { target ->
                    val p=ImageGeometry.screenPoint(target.first,target.second,vm.previewQuarterTurns)
                    val c=Offset(size.width*p.first,size.height*p.second)
                    val d=13.dp.toPx()
                    drawRect(Color(0xFF77CCFF),c-Offset(d,d),Size(d*2,d*2),style=Stroke(1.5.dp.toPx()))
                }
                if(tools.showThirds && completeFrame)for(i in 1..2){guide(Offset(size.width*i/3,0f),Offset(size.width*i/3,size.height));guide(Offset(0f,size.height*i/3),Offset(size.width,size.height*i/3))}
                if(tools.showCenterMarker){guide(Offset(center.x-8.dp.toPx(),center.y),Offset(center.x+8.dp.toPx(),center.y));guide(Offset(center.x,center.y-8.dp.toPx()),Offset(center.x,center.y+8.dp.toPx()))}
                if(tools.showFramelines && completeFrame){
                    val target=if(vm.previewQuarterTurns%2==1)1f/tools.guideAspect else tools.guideAspect
                    val w=if(size.width/size.height>target)size.height*target else size.width
                    val h=w/target
                    val x=(size.width-w)/2;val y=(size.height-h)/2
                    val mask=Color.Black.copy(alpha=.45f)
                    if(x>0){drawRect(mask,size=Size(x,size.height));drawRect(mask,Offset(x+w,0f),Size(x,size.height))}
                    if(y>0){drawRect(mask,size=Size(size.width,y));drawRect(mask,Offset(0f,y+h),Size(size.width,y))}
                    drawRect(Color.White.copy(alpha=.65f),Offset(x,y),Size(w,h),style=Stroke(1.dp.toPx()))
                    val safe=tools.safeArea
                    if(safe<.999f)drawRect(Color.White.copy(alpha=.35f),Offset((size.width-w*safe)/2,(size.height-h*safe)/2),Size(w*safe,h*safe),style=Stroke(.5.dp.toPx()))
                }
                val roll=vm.levelRoll?.let{((it+vm.previewQuarterTurns*90f+270f)%180f)-90f}
                if(tools.showLevel && roll!=null){
                    val r=size.minDimension*.14f
                    val color=if(abs(roll)<1f)Accent else Color(0xFFFFBE74)
                    drawLine(Color.White.copy(alpha=.5f),Offset(center.x-r,center.y),Offset(center.x+r,center.y),1.dp.toPx())
                    rotate(roll,center){drawLine(color,Offset(center.x-r,center.y),Offset(center.x+r,center.y),1.3.dp.toPx())}
                    val pitch=((vm.levelPitch ?: 0f)/45f).coerceIn(-1f,1f)*r
                    drawRect(color,Offset(center.x-5.dp.toPx(),center.y+pitch-2.dp.toPx()),Size(10.dp.toPx(),4.dp.toPx()),style=Stroke(1.dp.toPx()))
                }
            }
        }
    }
}

private fun compactWb(value:String)=when(value.lowercase()){
    "daylight"->"Daylight";"auto"->"AWB";"cloud"->"Cloudy";"shade"->"Shade";"incandescent"->"Tungsten";"fluorescent"->"Fluor.";"auto cool"->"AWBc";"auto warm"->"AWBw";else->value.replace("manual ","M")
}

@Composable
private fun ScopePanel(scopes:Scopes?,raster:ScopeRaster?,tools:MonitorTools,modifier:Modifier,horizontal:Boolean=false){
    val wave=remember(raster){raster?.waveform?.asImageBitmap()}
    val vectors=remember(raster){raster?.vectors?.asImageBitmap()}
    Column(modifier.background(Panel).padding(7.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("JPEG · BEFORE LUT",color=Quiet,fontSize=10.sp)
        if(scopes==null)Text("Calculating…",color=Quiet,fontSize=11.sp)
        val graphs: @Composable ()->Unit = {
        if(tools.showHistogram)ScopeGraph("Histogram · 0–255",Modifier.weight(1f)){s->
            val data=scopes ?: return@ScopeGraph
            val channels=if(tools.rgbHistogram)data.rgb.toList() else listOf(data.histogram)
            val colors=if(tools.rgbHistogram)listOf(Color(0xFFFF9393),Color(0xFF94DCA5),Color(0xFF8FB7FF)) else listOf(Accent)
            val maximum=channels.maxOf{it.maxOrNull() ?: 1}.coerceAtLeast(1)
            channels.forEachIndexed{c,values->val path=Path();values.forEachIndexed{x,n->val px=x/255f*s.width;val py=s.height-(sqrt(n.toFloat()/maximum)*s.height);if(x==0)path.moveTo(px,py) else path.lineTo(px,py)};drawPath(path,colors[c],style=Stroke(1.dp.toPx()))}
        }
        if(tools.showWaveform)ScopeGraph("Waveform · 0–100%",Modifier.weight(1f)){s->
            for(i in 1..3)drawLine(Color.White.copy(alpha=.12f),Offset(0f,s.height*i/4),Offset(s.width,s.height*i/4),.5.dp.toPx())
            wave?.let{drawImage(it,dstSize=IntSize(s.width.toInt().coerceAtLeast(1),s.height.toInt().coerceAtLeast(1)),filterQuality=FilterQuality.None)}
        }
        if(tools.showVectorscope)ScopeGraph("Vectorscope · Cb / Cr",Modifier.weight(1f)){s->
            val side=min(s.width,s.height);val x=(s.width-side)/2;val y=(s.height-side)/2
            drawCircle(Color.White.copy(alpha=.2f),side*.5f,Offset(s.width/2,s.height/2),style=Stroke(.5.dp.toPx()))
            drawLine(Color.White.copy(alpha=.2f),Offset(x,s.height/2),Offset(x+side,s.height/2),.5.dp.toPx());drawLine(Color.White.copy(alpha=.2f),Offset(s.width/2,y),Offset(s.width/2,y+side),.5.dp.toPx())
            vectors?.let{drawImage(it,dstOffset=IntOffset(x.toInt(),y.toInt()),dstSize=IntSize(side.toInt().coerceAtLeast(1),side.toInt().coerceAtLeast(1)),filterQuality=FilterQuality.None)}
        }
        }
        if(horizontal)Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){graphs()}
        else graphs()
    }
}

@Composable
private fun ScopeGraph(title:String,modifier:Modifier,draw:androidx.compose.ui.graphics.drawscope.DrawScope.(Size)->Unit){
    Column(modifier.fillMaxWidth()){
        Text(title,color=Quiet,fontSize=9.sp,maxLines=1)
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(top=4.dp)){draw(size)}
    }
}
