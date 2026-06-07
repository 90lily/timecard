package com.lily.timecard

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.lily.timecard.data.Repository
import com.lily.timecard.pasori.ACTION_USB_PERMISSION
import com.lily.timecard.pasori.PasoriManager
import com.lily.timecard.pasori.PasoriState
import com.lily.timecard.ui.TimeCardApp
import com.lily.timecard.ui.theme.TimeCardTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var pasoriManager: PasoriManager
    private lateinit var repository: Repository
    private var pendingDevice: UsbDevice? = null

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        lifecycleScope.launch { pasoriManager.connect(lifecycleScope, device) }
                    }
                    pendingDevice = null
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    device?.let { requestUsbPermission(it) }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    pasoriManager.disconnect()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = Repository(applicationContext)
        pasoriManager = PasoriManager(applicationContext)

        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            ContextCompat.registerReceiver(this, usbReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }

        setContent {
            TimeCardTheme {
                TimeCardApp(
                    repository = repository,
                    pasoriManager = pasoriManager,
                    onConnectRequested = { connectToReader() },
                    onDisconnectRequested = { pasoriManager.disconnect() }
                )
            }
        }

        // If a PaSoRi is already plugged in when the app launches.
        pasoriManager.findDevice()?.let { device ->
            if (pasoriManager.hasPermission(device)) {
                lifecycleScope.launch { pasoriManager.connect(lifecycleScope, device) }
            }
        }
    }

    private fun connectToReader() {
        val device = pasoriManager.findDevice()
        if (device == null) {
            return
        }
        if (pasoriManager.hasPermission(device)) {
            lifecycleScope.launch { pasoriManager.connect(lifecycleScope, device) }
        } else {
            requestUsbPermission(device)
        }
    }

    private fun requestUsbPermission(device: UsbDevice) {
        if (pendingDevice?.deviceId == device.deviceId) return
        pendingDevice = device
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(this, 0, Intent(ACTION_USB_PERMISSION), flags)
        pasoriManager.requestPermission(device, pendingIntent)
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(usbReceiver) } catch (_: Exception) {}
        if (pasoriManager.state.value !is PasoriState.Disconnected) pasoriManager.disconnect()
    }
}
