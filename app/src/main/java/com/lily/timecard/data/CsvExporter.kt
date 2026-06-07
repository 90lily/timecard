package com.lily.timecard.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object CsvExporter {

    fun export(context: Context, records: List<AttendanceRecord>, from: String, to: String): Intent {
        val header = "従業員ID,名前,日付,通所時間,帰宅時間\n"
        val rows = records.joinToString("\n") {
            "${it.userId},${it.name},${it.date},${it.inTime ?: ""},${it.outTime ?: ""}"
        }
        val content = "﻿$header$rows"

        val dir = File(context.getExternalFilesDir(null), "exports").apply { mkdirs() }
        val fileName = "タイムカード_${from}_$to.csv"
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(content.toByteArray(Charsets.UTF_8)) }

        val uri = FileProvider.getUriForFile(context, "com.lily.timecard.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
