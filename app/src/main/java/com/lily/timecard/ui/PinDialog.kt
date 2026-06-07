package com.lily.timecard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lily.timecard.ui.theme.DangerColor

private val Keys = listOf("1","2","3","4","5","6","7","8","9","C","0","←")

@Composable
fun PinDialog(title: String, expectedPin: String, onSuccess: () -> Unit, onCancel: () -> Unit) {
    var buffer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("4桁の数字を入力してください") }

    fun handleComplete(value: String) {
        if (value == expectedPin) {
            onSuccess()
        } else {
            error = true
            message = "パスワードが違います"
            buffer = ""
        }
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = if (error) DangerColor else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                PinDots(filled = buffer.length, error = error)
                Spacer(Modifier.height(24.dp))
                PinPad { key ->
                    error = false
                    when (key) {
                        "C" -> buffer = ""
                        "←" -> buffer = buffer.dropLast(1)
                        else -> if (buffer.length < 4) {
                            buffer += key
                            if (buffer.length == 4) handleComplete(buffer)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onCancel) { Text("キャンセル") }
            }
        }
    }
}

@Composable
fun PinChangeDialog(onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    var stage by remember { mutableStateOf(0) } // 0 = enter new, 1 = confirm
    var first by remember { mutableStateOf("") }
    var buffer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("新しい4桁パスワードを入力") }

    fun reset() {
        stage = 0; first = ""; buffer = ""; error = false
        message = "新しい4桁パスワードを入力"
    }

    fun handleComplete(value: String) {
        if (stage == 0) {
            first = value
            buffer = ""
            stage = 1
            message = "確認のためもう一度入力"
        } else {
            if (value == first) {
                onConfirm(value)
            } else {
                error = true
                message = "一致しません。最初からやり直してください"
                reset()
            }
        }
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("パスワード変更", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = if (error) DangerColor else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                PinDots(filled = buffer.length, error = error)
                Spacer(Modifier.height(24.dp))
                PinPad { key ->
                    error = false
                    when (key) {
                        "C" -> buffer = ""
                        "←" -> buffer = buffer.dropLast(1)
                        else -> if (buffer.length < 4) {
                            buffer += key
                            if (buffer.length == 4) {
                                val v = buffer
                                buffer = ""
                                handleComplete(v)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onCancel) { Text("キャンセル") }
            }
        }
    }
}

@Composable
private fun PinDots(filled: Int, error: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(4) { i ->
            val color = when {
                error -> DangerColor
                i < filled -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
            Surface(
                modifier = Modifier.size(18.dp).clip(CircleShape),
                color = if (i < filled || error) color else Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(2.dp, color)
            ) {}
        }
    }
}

@Composable
private fun PinPad(onKey: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    OutlinedButton(
                        onClick = { onKey(key) },
                        modifier = Modifier.size(64.dp)
                    ) { Text(key, style = MaterialTheme.typography.titleLarge) }
                }
            }
        }
    }
}
