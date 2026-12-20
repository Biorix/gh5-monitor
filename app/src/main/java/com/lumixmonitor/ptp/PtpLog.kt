package com.lumixmonitor.ptp

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Журнал диагностики: в памяти и в файле.
 *
 * Нужен потому, что телефон занят камерой в единственном USB-порту, поэтому
 * подключить его к компьютеру для `adb logcat` одновременно нельзя. Журнал
 * показывается на экране, а также пишется в файл — тогда он переживает падение
 * приложения и его можно забрать через adb.
 */
object PtpLog {

    private const val MAX_ENTRIES = 600
    private const val MAX_FILE_BYTES = 512 * 1024L

    private val entries = ArrayDeque<String>()
    private val pending = ArrayDeque<String>()
    private val fileLock = Any()
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val writer = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "lumix-log-writer").apply { isDaemon = true }
    }.apply {
        scheduleWithFixedDelay({ flush() }, 250, 250, TimeUnit.MILLISECONDS)
    }

    @Volatile
    private var file: File? = null

    /** Подключает файл-приёмник. Вызывается один раз при старте приложения. */
    fun init(target: File) {
        try {
            target.parentFile?.mkdirs()
            if (target.exists() && target.length() > MAX_FILE_BYTES) {
                target.delete()
            }
            target.appendText("--- Started ${Date()} ---\n")
        } catch (_: Throwable) {
            // отсутствие файла не должно мешать работе
        }
        file = target
    }

    @Synchronized
    fun add(message: String) {
        val line = "${timeFormat.format(Date())}  $message"
        entries.addLast(line)
        while (entries.size > MAX_ENTRIES) {
            entries.removeFirst()
        }
        pending.addLast(line)
        while (pending.size > MAX_ENTRIES) pending.removeFirst()
    }

    fun flush() {
        synchronized(fileLock) {
            val batch = synchronized(this) {
                if (pending.isEmpty()) return
                pending.joinToString("\n").also { pending.clear() }
            }
            writeToFile(batch)
        }
    }

    private fun writeToFile(line: String) {
        val target = file ?: return
        try {
            if (target.length() > MAX_FILE_BYTES) {
                target.writeText("--- Log truncated ---\n")
            }
            target.appendText(line + "\n")
        } catch (_: Throwable) {
            // запись журнала не должна ломать обмен с камерой
        }
    }

    @Synchronized
    fun snapshot(): List<String> = entries.toList()

    @Synchronized
    fun clear() {
        entries.clear()
    }

    /** Удобная запись в шестнадцатеричном виде. */
    fun hex(value: Int, digits: Int = 4): String = "0x%0${digits}X".format(value)
}
