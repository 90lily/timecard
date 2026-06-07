package com.lily.timecard

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.lily.timecard.data.Repository
import com.lily.timecard.nfc.NfcHelper
import com.lily.timecard.ui.TimeCardApp
import com.lily.timecard.ui.theme.TimeCardTheme

class MainActivity : ComponentActivity() {

    private lateinit var nfcHelper: NfcHelper
    private lateinit var repository: Repository

    // Holds the most recently scanned card IDm so Compose can react to it.
    private val scannedCardId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        nfcHelper = NfcHelper(this)
        repository = Repository(applicationContext)

        setContent {
            val cardId by remember { scannedCardId }
            TimeCardTheme {
                TimeCardApp(
                    repository = repository,
                    nfcAvailable = nfcHelper.isAvailable,
                    nfcEnabled = nfcHelper.isEnabled,
                    scannedCardId = cardId,
                    onScannedCardConsumed = { scannedCardId.value = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcHelper.enableForegroundDispatch()
    }

    override fun onPause() {
        super.onPause()
        nfcHelper.disableForegroundDispatch()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        nfcHelper.extractIdm(intent)?.let { idm ->
            scannedCardId.value = idm
        }
    }
}
