package com.lumixmonitor

import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.BadParcelableException
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import com.lumixmonitor.ui.LumixMonitorTheme
import com.lumixmonitor.ui.MonitorScreen
import com.lumixmonitor.usb.findStandardPtpInterface

/**
 * Единственная Activity приложения.
 *
 * Экран не гасится (монитор смотрят постоянно) и не пересоздаётся при повороте,
 * чтобы не рвать USB-соединение.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MonitorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersiveMode()

        setContent {
            LumixMonitorTheme {
                MonitorScreen(viewModel)
            }
        }

        handleUsbAttachIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUsbAttachIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onForeground()
    }

    override fun onPause(){viewModel.onBackground();super.onPause()}

    private fun handleUsbAttachIntent(intent: Intent?) {
        if (intent == null || intent.action != UsbManager.ACTION_USB_DEVICE_ATTACHED) return
        if (viewModel.isDemo || viewModel.connectionState is ConnectionState.Connected ||
            viewModel.connectionState is ConnectionState.Connecting
        ) return

        // Resolve the supplied name against Android's current USB device list.
        val deviceName = try {
            IntentCompat.getParcelableExtra(intent, UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                ?.deviceName
        } catch (_: BadParcelableException) {
            return
        } ?: return
        val usbManager = getSystemService(UsbManager::class.java) ?: return
        val device = usbManager.deviceList[deviceName] ?: return
        if (device.findStandardPtpInterface() != null && usbManager.hasPermission(device)) {
            viewModel.connect(device)
        }
    }

    /** Скрывает системные панели — liveview занимает весь экран (по свайпу показываются временно). */
    private fun enterImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
    }
}
