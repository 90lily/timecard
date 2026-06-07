package com.lily.timecard.nfc

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.NfcF

/**
 * Wraps NfcAdapter foreground dispatch and extracts the FeliCa IDm (card UID)
 * from a discovered NfcF tag, used as the unique card identifier.
 */
class NfcHelper(private val activity: Activity) {

    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)

    val isAvailable: Boolean get() = adapter != null
    val isEnabled: Boolean get() = adapter?.isEnabled == true

    fun enableForegroundDispatch() {
        val a = adapter ?: return
        if (!a.isEnabled) return
        val intent = Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pendingIntent = PendingIntent.getActivity(
            activity, 0, intent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val filters = arrayOf(IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED))
        val techLists = arrayOf(arrayOf(NfcF::class.java.name))
        a.enableForegroundDispatch(activity, pendingIntent, filters, techLists)
    }

    fun disableForegroundDispatch() {
        val a = adapter ?: return
        if (a.isEnabled) a.disableForegroundDispatch(activity)
    }

    /** Returns the IDm as an uppercase hex string, or null if not a FeliCa tag. */
    fun extractIdm(intent: Intent): String? {
        val tag: Tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG) ?: return null
        val nfcF = NfcF.get(tag) ?: return tagIdFallback(tag)
        return try {
            nfcF.connect()
            tag.id.toHex()
        } catch (e: Exception) {
            tagIdFallback(tag)
        } finally {
            try { nfcF.close() } catch (_: Exception) {}
        }
    }

    private fun tagIdFallback(tag: Tag): String? =
        tag.id?.let { it.toHex() }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02X".format(it) }
}
