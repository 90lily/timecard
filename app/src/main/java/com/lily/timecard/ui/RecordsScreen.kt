package com.lily.timecard.ui

import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lily.timecard.data.AttendanceRecord
import com.lily.timecard.data.CsvExporter
import com.lily.timecard.data.Member
import com.lily.timecard.data.Repository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(repository: Repository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var from by remember { mutableStateOf(monthStart()) }
    var to by remember { mutableStateOf(dateFmt.format(Date())) }
    var records by remember { mutableStateOf(listOf<AttendanceRecord>()) }
    var edits by remember { mutableStateOf(mapOf<String, Pair<String?, String?>>()) }
    var members by remember { mutableStateOf(listOf<Member>()) }
    var pickerTarget by remember { mutableStateOf<String?>(null) } // "from" | "to"

    suspend fun reload() {
        records = repository.recordDao.getByDateRange(from, to).sortedWith(
            compareByDescending<AttendanceRecord> { it.date }.thenBy { it.name }
        )
        edits = emptyMap()
    }

    LaunchedEffect(Unit) {
        members = repository.memberDao.getAll()
        reload()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader(title = "📋 記録表示", actions = { OutlinedButton(onClick = onBack) { Text("戻る") } })

        Column(Modifier.weight(1f).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickerTarget = "from" }) { Text("開始日: $from") }
                OutlinedButton(onClick = { pickerTarget = "to" }) { Text("終了日: $to") }
                Button(onClick = { scope.launch { reload() } }) { Text("表示") }
            }
            Spacer(Modifier.height(16.dp))

            if (records.isEmpty()) {
                Text("記録がありません", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            } else {
                Surface(tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(8.dp)) {
                        HeaderCell("日付", 100.dp); HeaderCell("ID", 60.dp); HeaderCell("名前", 100.dp)
                        HeaderCell("通所", 110.dp); HeaderCell("帰宅", 110.dp)
                    }
                }
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(records, key = { it.cardId + "|" + it.date }) { rec ->
                        val key = rec.cardId + "|" + rec.date
                        val (editIn, editOut) = edits[key] ?: (null to null)
                        RecordRow(
                            record = rec,
                            inValue = editIn ?: rec.inTime ?: "",
                            outValue = editOut ?: rec.outTime ?: "",
                            onInChange = { v -> edits = edits + (key to (v to (edits[key]?.second))) },
                            onOutChange = { v -> edits = edits + (key to ((edits[key]?.first) to v)) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = edits.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            var count = 0
                            for ((key, change) in edits) {
                                val (cardId, date) = key.split("|")
                                val rec = repository.recordDao.find(cardId, date) ?: continue
                                val updated = rec.copy(
                                    inTime = change.first ?: rec.inTime,
                                    outTime = change.second ?: rec.outTime
                                )
                                repository.recordDao.upsert(updated)
                                count++
                            }
                            Toast.makeText(context, "${count}件の記録を更新しました", Toast.LENGTH_SHORT).show()
                            reload()
                        }
                    }
                ) { Text("変更を保存") }

                OutlinedButton(onClick = {
                    scope.launch {
                        val all = repository.recordDao.getByDateRange(from, to)
                        val intent = CsvExporter.export(context, all, from, to)
                        context.startActivity(android.content.Intent.createChooser(intent, "CSVを共有"))
                    }
                }) { Text("CSV出力") }
            }

            Spacer(Modifier.height(16.dp))
            ManualEntryForm(repository = repository, members = members, onAdded = { scope.launch { reload() } })
        }
    }

    pickerTarget?.let { target ->
        val state = rememberDatePickerState(initialSelectedDateMillis = parseDateMillis(if (target == "from") from else to))
        DatePickerDialog(
            onDismissRequest = { pickerTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val str = millisToDateString(millis)
                        if (target == "from") from = str else to = str
                    }
                    pickerTarget = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickerTarget = null }) { Text("キャンセル") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(text, modifier = Modifier.width(width), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RecordRow(
    record: AttendanceRecord,
    inValue: String,
    outValue: String,
    onInChange: (String) -> Unit,
    onOutChange: (String) -> Unit
) {
    Surface(Modifier.fillMaxWidth(), tonalElevation = 0.5.dp) {
        Row(Modifier.padding(8.dp).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Text(record.date, modifier = Modifier.width(100.dp), style = MaterialTheme.typography.bodySmall)
            Text(record.userId, modifier = Modifier.width(60.dp), style = MaterialTheme.typography.bodySmall)
            Text(record.name, modifier = Modifier.width(100.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = inValue, onValueChange = onInChange,
                modifier = Modifier.width(110.dp), singleLine = true,
                placeholder = { Text("HH:mm:ss") }
            )
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = outValue, onValueChange = onOutChange,
                modifier = Modifier.width(110.dp), singleLine = true,
                placeholder = { Text("HH:mm:ss") }
            )
        }
    }
}

@Composable
private fun ManualEntryForm(repository: Repository, members: List<Member>, onAdded: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Member?>(null) }
    var date by remember { mutableStateOf(dateFmt.format(Date())) }
    var inTime by remember { mutableStateOf("") }
    var outTime by remember { mutableStateOf("") }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("ICカード忘れ — 手動で記録を追加", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))

            Box {
                OutlinedButton(onClick = { expanded = true }) {
                    Text(selected?.name ?: "利用者を選択")
                }
                androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    members.forEach { m ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("${m.name} (${m.userId})") },
                            onClick = { selected = m; expanded = false }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("日付 (yyyy-MM-dd)") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = inTime, onValueChange = { inTime = it }, label = { Text("通所時間") }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("HH:mm:ss") })
                OutlinedTextField(value = outTime, onValueChange = { outTime = it }, label = { Text("帰宅時間") }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("HH:mm:ss") })
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                val member = selected
                when {
                    member == null -> Toast.makeText(context, "利用者を選択してください", Toast.LENGTH_SHORT).show()
                    date.isBlank() -> Toast.makeText(context, "日付を入力してください", Toast.LENGTH_SHORT).show()
                    inTime.isBlank() && outTime.isBlank() -> Toast.makeText(context, "通所時間または帰宅時間を入力してください", Toast.LENGTH_SHORT).show()
                    else -> scope.launch {
                        val existing = repository.recordDao.find(member.cardId, date)
                        val rec = (existing ?: AttendanceRecord(member.cardId, date, member.userId, member.name)).copy(
                            inTime = inTime.ifBlank { existing?.inTime },
                            outTime = outTime.ifBlank { existing?.outTime }
                        )
                        repository.recordDao.upsert(rec)
                        inTime = ""; outTime = ""
                        Toast.makeText(context, "手動記録を追加しました", Toast.LENGTH_SHORT).show()
                        onAdded()
                    }
                }
            }) { Text("追加") }
        }
    }
}

private fun monthStart(): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tokyo"))
    cal.set(Calendar.DAY_OF_MONTH, 1)
    return dateFmt.format(cal.time)
}

private fun parseDateMillis(dateStr: String): Long = try {
    val parts = dateStr.split("-").map { it.toInt() }
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(parts[0], parts[1] - 1, parts[2])
    cal.timeInMillis
} catch (e: Exception) { System.currentTimeMillis() }

private fun millisToDateString(millis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date(millis))
}
