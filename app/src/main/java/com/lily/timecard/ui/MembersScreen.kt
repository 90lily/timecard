package com.lily.timecard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lily.timecard.data.Member
import com.lily.timecard.data.Repository
import com.lily.timecard.pasori.PasoriManager
import com.lily.timecard.pasori.PasoriState
import com.lily.timecard.ui.theme.DangerColor
import kotlinx.coroutines.launch

@Composable
fun MembersScreen(
    repository: Repository,
    pasoriManager: PasoriManager,
    onBack: () -> Unit,
    onChangePin: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val members by repository.memberDao.observeAll().collectAsState(initial = emptyList())
    val readerState by pasoriManager.state.collectAsState()

    var userId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var cardId by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<Member?>(null) }

    LaunchedEffect(Unit) {
        pasoriManager.cardScanned.collect { scanned ->
            if (listening) {
                cardId = scanned
                listening = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader(title = "👥 利用者管理", actions = { OutlinedButton(onClick = onBack) { Text("戻る") } })

        Column(Modifier.weight(1f).padding(16.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("新規登録", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = userId, onValueChange = { userId = it },
                        label = { Text("従業員ID（例: 001）") }, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("名前") }, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cardId, onValueChange = { cardId = it },
                        label = { Text("カードID（NFC読取で自動入力）") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (readerState is PasoriState.Connected) {
                                    listening = true
                                    errorMessage = null
                                } else {
                                    errorMessage = "カードリーダーが接続されていません"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (listening) "カードをかざしてください…" else "カード読取") }
                        Button(
                            onClick = {
                                val uid = userId.trim()
                                val nm = name.trim()
                                val cid = cardId.trim()
                                when {
                                    uid.isEmpty() || nm.isEmpty() -> errorMessage = "従業員IDと名前は必須です"
                                    else -> scope.launch {
                                        if (repository.memberDao.findByUserId(uid) != null) {
                                            errorMessage = "この従業員IDは既に登録されています"
                                            return@launch
                                        }
                                        val finalCardId = cid.ifEmpty { "MANUAL_$uid" }
                                        if (cid.isNotEmpty() && repository.memberDao.findByCardId(cid) != null) {
                                            errorMessage = "このカードIDは既に登録されています"
                                            return@launch
                                        }
                                        repository.memberDao.insert(Member(uid, nm, finalCardId))
                                        userId = ""; name = ""; cardId = ""; errorMessage = null
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("登録") }
                    }
                    errorMessage?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, color = DangerColor, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("登録済み利用者 (${members.size})", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))

            if (members.isEmpty()) {
                Text("利用者が登録されていません", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            } else {
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(members, key = { it.userId }) { member ->
                        Surface(Modifier.fillMaxWidth().padding(vertical = 4.dp), tonalElevation = 1.dp) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(member.name, fontWeight = FontWeight.Bold)
                                    Text("ID: ${member.userId}　カード: ${member.cardId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { pendingDelete = member }) {
                                    Text("削除", color = DangerColor)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onChangePin) { Text("管理パスワードを変更") }
        }
    }

    pendingDelete?.let { member ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("削除の確認") },
            text = { Text("「${member.name}」を削除しますか？") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repository.memberDao.delete(member) }
                    pendingDelete = null
                }) { Text("削除", color = DangerColor) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("キャンセル") } }
        )
    }
}
