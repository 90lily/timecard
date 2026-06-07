package com.lily.timecard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lily.timecard.data.Repository
import com.lily.timecard.pasori.PasoriManager
import com.lily.timecard.pasori.PasoriState
import com.lily.timecard.ui.theme.DangerColor
import com.lily.timecard.ui.theme.SuccessColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainScreen(
    repository: Repository,
    pasoriManager: PasoriManager,
    onConnectRequested: () -> Unit,
    onDisconnectRequested: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenMembers: () -> Unit
) {
    var mode by remember { mutableStateOf(Repository.StampMode.IN) }
    var status by remember { mutableStateOf("ICカードをリーダーにかざしてください") }
    var statusType by remember { mutableStateOf(StatusType.NORMAL) }
    var resultOverlay by remember { mutableStateOf<StampOverlay?>(null) }

    val readerState by pasoriManager.state.collectAsState()

    LaunchedEffect(Unit) {
        pasoriManager.cardScanned.collect { cardId ->
            when (val result = repository.stampByCardId(cardId, mode)) {
                is Repository.StampResult.Success -> {
                    val action = if (result.mode == Repository.StampMode.IN) "通所" else "帰宅"
                    status = "${result.member.name} — $action ${result.time}"
                    statusType = StatusType.SUCCESS
                    resultOverlay = StampOverlay(result.member.name, "${action}しました", result.time, result.mode)
                }
                Repository.StampResult.UnknownCard -> {
                    status = "未登録カード: $cardId"
                    statusType = StatusType.ERROR
                    resultOverlay = StampOverlay("", "未登録のカードです", "ID: $cardId", Repository.StampMode.OUT)
                }
            }
        }
    }

    LaunchedEffect(status, statusType) {
        if (statusType != StatusType.NORMAL) {
            delay(4000)
            status = modeLabel(mode)
            statusType = StatusType.NORMAL
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader(
            title = "⏱ タイムカード",
            actions = {
                OutlinedButton(onClick = onOpenRecords) { Text("記録表示") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onOpenMembers) { Text("利用者管理") }
            }
        )

        ReaderStatusBar(state = readerState, onConnect = onConnectRequested, onDisconnect = onDisconnectRequested)

        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ClockDisplay()
        }

        Surface(color = MaterialTheme.colorScheme.surface) {
            Text(
                text = status,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                color = when (statusType) {
                    StatusType.SUCCESS -> SuccessColor
                    StatusType.ERROR -> DangerColor
                    StatusType.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (statusType == StatusType.NORMAL) FontWeight.Normal else FontWeight.Bold
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StampModeButton(
                label = "通所", selected = mode == Repository.StampMode.IN,
                modifier = Modifier.weight(1f)
            ) {
                mode = Repository.StampMode.IN
                status = modeLabel(mode); statusType = StatusType.NORMAL
            }
            StampModeButton(
                label = "帰宅", selected = mode == Repository.StampMode.OUT,
                modifier = Modifier.weight(1f)
            ) {
                mode = Repository.StampMode.OUT
                status = modeLabel(mode); statusType = StatusType.NORMAL
            }
        }
    }

    resultOverlay?.let { overlay ->
        StampResultOverlay(overlay) { resultOverlay = null }
    }
}

private enum class StatusType { NORMAL, SUCCESS, ERROR }
private fun modeLabel(mode: Repository.StampMode) =
    "「${if (mode == Repository.StampMode.IN) "通所" else "帰宅"}」を選択中"

data class StampOverlay(val name: String, val action: String, val time: String, val mode: Repository.StampMode)

@Composable
fun AppHeader(title: String, actions: @Composable Row.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
        }
    }
}

@Composable
private fun ReaderStatusBar(state: PasoriState, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    val (color, label) = when (state) {
        is PasoriState.Connected -> SuccessColor to "接続中 — カード待機中"
        is PasoriState.Connecting -> Color(0xFFF59E0B) to "接続中…"
        is PasoriState.Error -> DangerColor to state.message
        PasoriState.Disconnected -> Color(0xFF94A3B8) to "カードリーダー未接続"
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        if (state is PasoriState.Connected) {
            OutlinedButton(onClick = onDisconnect) { Text("切断") }
        } else {
            Button(onClick = onConnect) { Text("リーダー接続") }
        }
    }
}

@Composable
private fun ClockDisplay() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }
    val dateFmt = remember { SimpleDateFormat("yyyy / MM / dd (E)", Locale.JAPAN) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.JAPAN) }
    Text(dateFmt.format(now), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text(
        timeFmt.format(now),
        fontSize = 64.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 3.sp
    )
}

@Composable
private fun StampModeButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(96.dp),
        shape = RoundedCornerShape(12.dp),
        colors = if (selected) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                 else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface)
    ) {
        Text(label, fontSize = 28.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun StampResultOverlay(overlay: StampOverlay, onDismiss: () -> Unit) {
    LaunchedEffect(overlay) {
        delay(3000)
        onDismiss()
    }
    val bg = if (overlay.mode == Repository.StampMode.OUT) Color(0xEB2563EB.toInt()) else Color(0xEB16A34A.toInt())
    Box(
        Modifier.fillMaxSize().background(bg),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (overlay.name.isNotEmpty()) {
                Text(overlay.name + "さん", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
            }
            Text(overlay.action, color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(8.dp))
            Text(overlay.time, color = Color.White.copy(alpha = 0.9f), fontSize = 56.sp, fontWeight = FontWeight.Bold)
        }
    }
}
