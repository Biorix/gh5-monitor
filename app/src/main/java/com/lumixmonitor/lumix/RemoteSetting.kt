package com.lumixmonitor.lumix

/** Only these known setting identifiers may be written by the extended controls. */
data class RemoteSetting(val code: Int, val label: String, val section: String, val signed: Boolean = false) {
    fun text(value: Int): String = when(code) {
        0x02000052 -> "${value}K"
        0x02000172 -> if(value == 1) "On" else "Off"
        0x06000011 -> listOf("P", "A", "S", "M").getOrNull(value) ?: "—"
        0x06000012 -> listOf("No downconversion", "1080p", "Auto").getOrNull(value) ?: "—"
        0x06000014 -> listOf("AVCHD", "MJPEG", "MP4", "MOV", "MP4 LPCM", "MP4 HEVC").getOrNull(value) ?: "Format $value"
        0x06000013 -> VideoQualityNames.values[value]?.replace("QFHD","UHD")?.replace("MBPS","Mbit/s")?.removePrefix("MP4 ")?.removePrefix("MOV ") ?: "Mode $value"
        else -> if(signed) PanasonicData.signedMagnitude(value).let { if(it > 0) "+$it" else it.toString() } else value.toString()
    }
    companion object {
        /** Movie configuration uses a separate Panasonic operation from still-camera properties. */
        fun writeOpcode(code:Int):Int=when(code ushr 24){
            2->0x9403
            6->0x9409
            else->throw IllegalArgumentException("Unsupported property namespace")
        }
        val all = listOf(
            RemoteSetting(0x02000052,"WB temperature","WB"),
            RemoteSetting(0x02000053,"WB A/B","WB",true), RemoteSetting(0x02000054,"WB G/M","WB",true),
            RemoteSetting(0x02000012,"Contrast","Profile",true), RemoteSetting(0x02000013,"Sharpness","Profile",true),
            RemoteSetting(0x02000014,"Noise reduction","Profile",true), RemoteSetting(0x02000015,"Saturation","Profile",true),
            RemoteSetting(0x02000017,"Hue","Profile",true),
            RemoteSetting(0x02000172,"Constant Preview","Preview"),
            RemoteSetting(0x06000011,"Video exposure","Video"), RemoteSetting(0x06000014,"Recording format","Video"),
            RemoteSetting(0x06000013,"Recording quality","Video"), RemoteSetting(0x06000012,"HDMI","Video"),
        )
        val groups = listOf(0x02000010, 0x02000050, 0x02000170, 0x06000010)
    }
}
