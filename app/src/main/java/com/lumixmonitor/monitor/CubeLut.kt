package com.lumixmonitor.monitor

import java.io.Reader

/** A bounded SDR .cube parser. Red varies fastest, then green, then blue. */
data class CubeLut(val title: String, val size: Int, val domainMin: FloatArray,
    val domainMax: FloatArray, val rgb: FloatArray) {
    fun atlas(): ByteArray {
        val result = ByteArray(size * size * size * 4)
        for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
            val source = ((b * size + g) * size + r) * 3
            val target = (g * size * size + b * size + r) * 4
            for (c in 0..2) result[target+c] = (rgb[source+c].coerceIn(0f,1f)*255f+0.5f).toInt().toByte()
            result[target+3] = 255.toByte()
        }
        return result
    }

    companion object {
        fun parse(reader: Reader, name: String = "LUT"): CubeLut {
            var title = name
            var size = 0
            var values: FloatArray? = null
            var at = 0
            var characters = 0
            var min = floatArrayOf(0f,0f,0f)
            var max = floatArrayOf(1f,1f,1f)
            reader.buffered().forEachLine { raw ->
                characters += raw.length
                require(characters <= 16_000_000 && raw.length <= 4096) { "LUT is too large" }
                val line = raw.substringBefore('#').trim().removePrefix("\uFEFF")
                if (line.isEmpty()) return@forEachLine
                val parts = line.split(Regex("\\s+"))
                fun triple(): FloatArray {
                    require(parts.size == 4) { "Invalid DOMAIN" }
                    return FloatArray(3) { parts[it+1].toFloat().also { v -> require(v.isFinite()) } }
                }
                when (parts[0]) {
                    "TITLE" -> title = line.substringAfter("TITLE").trim().trim('"').take(80)
                    "LUT_1D_SIZE" -> error("A 3D LUT is required")
                    "LUT_3D_SIZE" -> {
                        require(size == 0 && parts.size == 2) { "Duplicate LUT size" }
                        size = parts[1].toInt()
                        require(size in 2..64) { "Supported LUT sizes are 2 to 64" }
                        values = FloatArray(size*size*size*3)
                    }
                    "DOMAIN_MIN" -> min = triple()
                    "DOMAIN_MAX" -> max = triple()
                    else -> {
                        val output = requireNotNull(values) { "LUT_3D_SIZE must appear first" }
                        require(parts.size == 3 && at+3 <= output.size) { "Invalid number of LUT values" }
                        for (part in parts) output[at++] = part.toFloat().also { require(it.isFinite()) { "Non-finite LUT value" } }
                    }
                }
            }
            val output = requireNotNull(values) { "Missing LUT_3D_SIZE" }
            require(at == output.size) { "Incomplete LUT: $at of ${output.size} values" }
            require((0..2).all { max[it] > min[it] }) { "Invalid DOMAIN range" }
            return CubeLut(title,size,min,max,output)
        }
    }
}
