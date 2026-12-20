package com.lumixmonitor.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumixmonitor.MonitorViewModel

@Composable
internal fun PreviewDiagnosisPanel(vm:MonitorViewModel){
    val diagnosis=vm.previewDiagnosis
    val quiet=Color(0xFF9CA9B5)
    Text("Compare preview brightness while keeping GH5 exposure fixed.",color=Color.White,fontSize=14.sp)
    Row(Modifier.fillMaxWidth().heightIn(min=52.dp).clickable{vm.neutralPreview=!vm.neutralPreview},verticalAlignment=Alignment.CenterVertically){
        Text("Unmodified USB preview",color=Color.White,fontSize=14.sp,modifier=Modifier.weight(1f))
        Switch(vm.neutralPreview,{vm.neutralPreview=it})
    }
    Text("Temporarily hides LUT, preview correction, false color, peaking, and zebra on the phone. The GH5 processing still applies and your saved settings are retained.",color=quiet,fontSize=12.sp)
    Text("1. Use a static scene with the same fixed ISO, shutter speed, aperture, and white balance in both modes. Turn off MF Assist and unfreeze the frame.\n2. Select Photo mode on the GH5, wait 2 seconds, and save the Photo sample.\n3. Select Video mode on the GH5, wait 2 seconds, and save the Video sample. You can leave recording off.",color=Color.White,fontSize=13.sp)
    listOf("photo" to "Photo","video" to "Video").forEach{(slot,label)->
        OutlinedButton(onClick={vm.capturePreviewDiagnosis(slot)},enabled=!diagnosis.busy && !vm.isDemo,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
            Text("Save $label sample",fontSize=14.sp)
        }
        val capture=diagnosis.captures[slot]
        if(capture==null)Text("$label: sample pending",color=quiet,fontSize=12.sp)
        else {
            capture.thumbnail?.let{Image(it.asImageBitmap(),"Original USB preview: $label",Modifier.fillMaxWidth().height(110.dp),contentScale=ContentScale.Fit)}
            Text(capture.summary,color=quiet,fontSize=12.sp)
        }
    }
    if(diagnosis.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(diagnosis.message.isNotBlank())Text(diagnosis.message,color=Color(0xFFB4E4CC),fontSize=12.sp)
    OutlinedButton(onClick={diagnosis.export()},enabled=!diagnosis.busy && diagnosis.captures.isNotEmpty(),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
        Text("Export comparison ZIP",fontSize=14.sp)
    }
    Text("The ZIP contains the original JPEG, the decoded PNG, and settings read from the camera. Brightness values describe the JPEG only. GH5 video range, LCD brightness, and View Assist require manual checks. A single dark or bright frame cannot establish video range.",color=quiet,fontSize=12.sp)
    Text("If the original USB preview is brighter only in Video mode, compare Luminance Level, Photo Style, HLG/V-Log View Assist, and monitor settings on the GH5. The app leaves those settings as you configured them.",color=quiet,fontSize=12.sp)
}
