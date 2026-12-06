package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.BuildConfig

object AppActionHelpers {

    fun openDialer(context: Context, rawPhoneNumber: String) {
        val cleaned = rawPhoneNumber.trim()
        if (cleaned.isEmpty()) return
        val dialUri = Uri.parse("tel:${Uri.encode(cleaned)}")
        val intent = Intent(Intent.ACTION_DIAL, dialUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No dialer app found on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareApp(context: Context) {
        val shareText = buildString {
            appendLine("GST Client Manager (v${BuildConfig.VERSION_NAME})")
            appendLine("Manage GST clients, track Monthly & Quarterly (QRMP) GSTR-1 and GSTR-3B returns, record client narrations, and export Excel/CSV backups.")
            appendLine()
            append("Developed & Managed by ANVIK AND ASSOCIATES")
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "GST Client Manager")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Share GST Client Manager").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open share menu.", Toast.LENGTH_SHORT).show()
        }
    }
}
