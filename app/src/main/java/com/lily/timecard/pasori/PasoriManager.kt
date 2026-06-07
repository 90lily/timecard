package com.lily.timecard.pasori

import android.app.PendingIntent
import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

private const val VENDOR_SONY = 0x054c
private const val USB_TIMEOUT_MS = 1000
const val ACTION_USB_PERMISSION = "com.lily.timecard.USB_PERMISSION"

sealed class PasoriState {
    object Disconnected : PasoriState()
    object Connecting : PasoriState()
    object Connected : PasoriState()
    data class Error(val message: String) : PasoriState()
}

/**
 * Drives a Sony PaSoRi RC-S380 over USB Host (bulk transfer), porting the
 * init/poll byte sequences used by the WebUSB implementation in index.html.
 */
class PasoriManager(context: Context) {
    private val appContext = context.applicationContext
    private val usbManager = appContext.getSystemService(Context.USB_SERVICE) as UsbManager

    private val _state = MutableStateFlow<PasoriState>(PasoriState.Disconnected)
    val state: StateFlow<PasoriState> = _state.asStateFlow()

    private val _cardScanned = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val cardScanned: SharedFlow<String> = _cardScanned.asSharedFlow()

    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var endpointOut: UsbEndpoint? = null
    private var endpointIn: UsbEndpoint? = null
    private var pollingJob: Job? = null

    private var lastIdm: String? = null
    private var lastIdmTime = 0L

    fun findDevice(): UsbDevice? = usbManager.deviceList.values.firstOrNull { it.vendorId == VENDOR_SONY }

    fun hasPermission(device: UsbDevice): Boolean = usbManager.hasPermission(device)

    fun requestPermission(device: UsbDevice, pendingIntent: PendingIntent) {
        usbManager.requestPermission(device, pendingIntent)
    }

    suspend fun connect(scope: CoroutineScope, device: UsbDevice) {
        _state.value = PasoriState.Connecting
        withContext(Dispatchers.IO) {
            try {
                val conn = usbManager.openDevice(device) ?: error("デバイスを開けませんでした")
                val iface = device.getInterface(0)
                if (!conn.claimInterface(iface, true)) error("インターフェースの取得に失敗しました")

                var outEp: UsbEndpoint? = null
                var inEp: UsbEndpoint? = null
                for (i in 0 until iface.endpointCount) {
                    val ep = iface.getEndpoint(i)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_OUT) outEp = ep
                        if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep
                    }
                }
                if (outEp == null || inEp == null) error("バルク転送エンドポイントが見つかりません")

                connection = conn
                usbInterface = iface
                endpointOut = outEp
                endpointIn = inEp

                initRcS380()
            } catch (e: Exception) {
                cleanup()
                _state.value = PasoriState.Error(e.message ?: "接続に失敗しました")
                return@withContext
            }
        }
        if (_state.value !is PasoriState.Error) {
            _state.value = PasoriState.Connected
            startPolling(scope)
        }
    }

    fun disconnect() {
        pollingJob?.cancel()
        pollingJob = null
        cleanup()
        _state.value = PasoriState.Disconnected
    }

    private fun cleanup() {
        try {
            usbInterface?.let { connection?.releaseInterface(it) }
            connection?.close()
        } catch (_: Exception) {}
        connection = null
        usbInterface = null
        endpointOut = null
        endpointIn = null
    }

    private fun startPolling(scope: CoroutineScope) {
        pollingJob?.cancel()
        pollingJob = scope.launch(Dispatchers.IO) {
            var errorCount = 0
            while (isActive && connection != null) {
                try {
                    val idm = pollOnce()
                    errorCount = 0
                    if (idm != null) {
                        val now = System.currentTimeMillis()
                        if (idm != lastIdm || (now - lastIdmTime) > 3000) {
                            lastIdm = idm
                            lastIdmTime = now
                            _cardScanned.emit(idm)
                        }
                    }
                } catch (e: Exception) {
                    errorCount++
                    if (errorCount >= 5) {
                        _state.value = PasoriState.Error("リーダーとの通信エラー — 再接続してください")
                        cleanup()
                        break
                    }
                    delay(1000)
                }
                delay(300)
            }
        }
    }

    // ───────────────────────────────────────────
    //  Low-level USB I/O (bulk transfer)
    // ───────────────────────────────────────────
    private fun send(data: IntArray) {
        val bytes = data.toByteArray()
        val conn = connection ?: error("未接続")
        val ep = endpointOut ?: error("未接続")
        val sent = conn.bulkTransfer(ep, bytes, bytes.size, USB_TIMEOUT_MS)
        if (sent < 0) error("送信に失敗しました")
    }

    private fun recv(len: Int): ByteArray {
        val conn = connection ?: error("未接続")
        val ep = endpointIn ?: error("未接続")
        val buffer = ByteArray(len)
        val received = conn.bulkTransfer(ep, buffer, len, USB_TIMEOUT_MS)
        if (received < 0) error("受信に失敗しました")
        return buffer.copyOf(received)
    }

    // ───────────────────────────────────────────
    //  RC-S380 init sequence (ported from saturday06/webusb-felica,
    //  matching the byte sequences used by the WebUSB implementation)
    // ───────────────────────────────────────────
    private fun initRcS380() {
        // ACK
        send(intArrayOf(0x00, 0x00, 0xff, 0x00, 0xff, 0x00))

        // SetCommandType 01
        send(intArrayOf(0x00, 0x00, 0xff, 0xff, 0xff, 0x03, 0x00, 0xfd, 0xd6, 0x2a, 0x01, 0xff, 0x00))
        recv(6); recv(13)

        // GetFirmwareVersion
        send(intArrayOf(0x00, 0x00, 0xff, 0xff, 0xff, 0x02, 0x00, 0xfe, 0xd6, 0x20, 0x0a, 0x00))
        recv(6); recv(19)

        // GetPDDataVersion
        send(intArrayOf(0x00, 0x00, 0xff, 0xff, 0xff, 0x02, 0x00, 0xfe, 0xd6, 0x22, 0x08, 0x00))
        recv(6); recv(19)

        // SwitchRF off
        send(intArrayOf(0x00, 0x00, 0xff, 0xff, 0xff, 0x03, 0x00, 0xfd, 0xd6, 0x06, 0x00, 0x24, 0x00))
        recv(6); recv(13)

        // SwitchRF on
        send(intArrayOf(0x00, 0x00, 0xff, 0xff, 0xff, 0x06, 0x00, 0xfa, 0xd6, 0x00, 0x02, 0x03, 0x0f, 0x03, 0x13, 0x00))
        recv(6); recv(13)

        // InSetProtocol (part 1)
        send(intArrayOf(
            0x00, 0x00, 0xff, 0xff, 0xff, 0x28, 0x00, 0xd8,
            0xd6, 0x02, 0x00, 0x18, 0x01, 0x01, 0x02, 0x01,
            0x03, 0x00, 0x04, 0x00, 0x05, 0x00, 0x06, 0x00,
            0x07, 0x08, 0x08, 0x00, 0x09, 0x00, 0x0a, 0x00,
            0x0b, 0x00, 0x0c, 0x00, 0x0e, 0x04, 0x0f, 0x00,
            0x10, 0x00, 0x11, 0x00, 0x12, 0x00, 0x13, 0x06,
            0x4b, 0x00
        ))
        recv(6); recv(13)

        // InSetProtocol (part 2)
        send(intArrayOf(0x00, 0x00, 0xff, 0xff, 0xff, 0x04, 0x00, 0xfc, 0xd6, 0x02, 0x00, 0x18, 0x10, 0x00))
        recv(6); recv(13)
    }

    // ───────────────────────────────────────────
    //  Poll for a FeliCa card (no re-init); returns its IDm in hex, or null
    // ───────────────────────────────────────────
    private fun pollOnce(): String? {
        // InCommRF: FeliCa Polling (system code FFFF, time slot 00, request code 01)
        val pollCmd = intArrayOf(
            0x00, 0x00, 0xff, 0xff, 0xff, 0x0a, 0x00, 0xf6,
            0xd6, 0x04, 0x6e, 0x00, 0x06, 0x00, 0xff, 0xff, 0x01, 0x00,
            0xb3, 0x00
        )
        send(pollCmd)
        recv(6) // ACK
        val res = recv(64)

        // Strategy 1: locate the "D7 05 00 00 00" success marker, then the
        // FeliCa response code 0x01 followed by the 8-byte IDm.
        for (i in 0 until res.size - 4) {
            if (res.u(i) == 0xd7 && res.u(i + 1) == 0x05 && res.u(i + 2) == 0x00 &&
                res.u(i + 3) == 0x00 && res.u(i + 4) == 0x00) {
                val end = minOf(i + 15, res.size - 9)
                for (j in i + 5 until end) {
                    if (res.u(j) == 0x01) {
                        val idm = res.copyOfRange(j + 1, j + 9)
                        val idmHex = idm.toHexUpper()
                        if (idmHex != "0000000000000000") return idmHex
                    }
                }
                return null // status OK but no card present
            }
        }

        // Strategy 2: scan for response code 0x01 preceded by a plausible length byte
        for (i in 5 until res.size - 9) {
            if (res.u(i) == 0x01 && res.u(i - 1) >= 0x12) {
                val idm = res.copyOfRange(i + 1, i + 9)
                if (idm.any { it.toInt() != 0 }) return idm.toHexUpper()
            }
        }
        return null
    }

    private fun IntArray.toByteArray(): ByteArray = ByteArray(size) { this[it].toByte() }
    private fun ByteArray.u(index: Int): Int = this[index].toInt() and 0xFF
    private fun ByteArray.toHexUpper(): String = joinToString("") { "%02X".format(it) }
}
