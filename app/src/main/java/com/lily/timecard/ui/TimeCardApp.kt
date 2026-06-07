package com.lily.timecard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lily.timecard.data.Repository

enum class Screen { MAIN, RECORDS, MEMBERS }

@Composable
fun TimeCardApp(
    repository: Repository,
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    scannedCardId: String?,
    onScannedCardConsumed: () -> Unit
) {
    var screen by remember { mutableStateOf(Screen.MAIN) }
    var pinTarget by remember { mutableStateOf<Screen?>(null) }
    var showPinChange by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        when (screen) {
            Screen.MAIN -> MainScreen(
                repository = repository,
                nfcAvailable = nfcAvailable,
                nfcEnabled = nfcEnabled,
                scannedCardId = scannedCardId,
                onScannedCardConsumed = onScannedCardConsumed,
                onOpenRecords = { pinTarget = Screen.RECORDS },
                onOpenMembers = { pinTarget = Screen.MEMBERS }
            )
            Screen.RECORDS -> RecordsScreen(repository = repository, onBack = { screen = Screen.MAIN })
            Screen.MEMBERS -> MembersScreen(
                repository = repository,
                nfcAvailable = nfcAvailable,
                scannedCardId = scannedCardId,
                onScannedCardConsumed = onScannedCardConsumed,
                onBack = { screen = Screen.MAIN },
                onChangePin = { showPinChange = true }
            )
        }

        pinTarget?.let { target ->
            PinDialog(
                title = "管理パスワード",
                expectedPin = repository.settings.adminPin,
                onSuccess = {
                    pinTarget = null
                    screen = target
                },
                onCancel = { pinTarget = null }
            )
        }

        if (showPinChange) {
            PinChangeDialog(
                onConfirm = { newPin ->
                    repository.settings.adminPin = newPin
                    showPinChange = false
                },
                onCancel = { showPinChange = false }
            )
        }
    }
}
