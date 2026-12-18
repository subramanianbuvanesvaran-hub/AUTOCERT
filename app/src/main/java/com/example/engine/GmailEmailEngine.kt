package com.example.engine

import android.content.Context
import android.content.Intent
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface EmailSendOutcome {
    data class Sent(val messageId: String) : EmailSendOutcome
    data class Failed(val errorMessage: String, val tokenExpired: Boolean = false) : EmailSendOutcome
}

object GmailEmailEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun sendEmailWithGmailApi(
        accessToken: String,
        senderName: String,
        senderEmail: String,
        recipientEmail: String,
        subject: String,
        bodyText: String,
        attachmentFile: File?
    ): EmailSendOutcome = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext EmailSendOutcome.Failed("Gmail API OAuth token is missing. Connect Gmail in Step 1.")
        }
        try {
            val rawMime = buildMimeMessage(
                senderName = senderName,
                senderEmail = senderEmail,
                recipientEmail = recipientEmail,
                subject = subject,
                bodyText = bodyText,
                attachmentFile = attachmentFile
            )
            val encodedRaw = Base64.encodeToString(
                rawMime.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val jsonPayload = JSONObject().apply {
                put("raw", encodedRaw)
            }.toString()

            val request = Request.Builder()
                .url("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .post(jsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val msgId = runCatching { JSONObject(respBody).optString("id") }.getOrDefault("")
                    EmailSendOutcome.Sent(msgId.ifBlank { "gmail_sent" })
                } else {
                    val apiErr = runCatching {
                        JSONObject(respBody).optJSONObject("error")?.optString("message")
                    }.getOrNull().orEmpty()
                    val msg = "Gmail API HTTP ${response.code}: ${apiErr.ifBlank { response.message }}"
                    EmailSendOutcome.Failed(msg, tokenExpired = response.code == 401)
                }
            }
        } catch (e: Exception) {
            EmailSendOutcome.Failed(e.localizedMessage ?: "Network failure sending via Gmail API")
        }
    }

    private fun buildMimeMessage(
        senderName: String,
        senderEmail: String,
        recipientEmail: String,
        subject: String,
        bodyText: String,
        attachmentFile: File?
    ): String {
        val boundary = "AutoCert_${UUID.randomUUID().toString().replace("-", "")}"
        val encodedSubject = "=?UTF-8?B?${Base64.encodeToString(subject.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)}?="
        val htmlBody = bodyText
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")
            .replace(Regex("_(.+?)_"), "<em>$1</em>")
            .replace("\n", "<br/>")

        val sb = StringBuilder()
        sb.append("From: ${senderName.ifBlank { "AutoCert" }} <$senderEmail>\r\n")
        sb.append("To: $recipientEmail\r\n")
        sb.append("Subject: $encodedSubject\r\n")
        sb.append("MIME-Version: 1.0\r\n")
        sb.append("Content-Type: multipart/mixed; boundary=\"$boundary\"\r\n\r\n")

        sb.append("--$boundary\r\n")
        sb.append("Content-Type: text/html; charset=\"UTF-8\"\r\n")
        sb.append("Content-Transfer-Encoding: 7bit\r\n\r\n")
        sb.append("<div style=\"font-family:Inter,Arial,sans-serif;line-height:1.6;color:#111315;\">$htmlBody</div>\r\n\r\n")

        if (attachmentFile != null && attachmentFile.exists()) {
            val pdfBytes = attachmentFile.readBytes()
            val pdfBase64 = Base64.encodeToString(pdfBytes, Base64.DEFAULT)
            sb.append("--$boundary\r\n")
            sb.append("Content-Type: application/pdf; name=\"${attachmentFile.name}\"\r\n")
            sb.append("Content-Disposition: attachment; filename=\"${attachmentFile.name}\"\r\n")
            sb.append("Content-Transfer-Encoding: base64\r\n\r\n")
            sb.append(pdfBase64)
            sb.append("\r\n")
        }

        sb.append("--$boundary--\r\n")
        return sb.toString()
    }

    fun launchDeviceEmailClient(
        context: Context,
        recipientEmail: String,
        subject: String,
        bodyText: String,
        attachmentFile: File?
    ): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, bodyText)
                if (attachmentFile != null && attachmentFile.exists()) {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        attachmentFile
                    )
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            context.startActivity(Intent.createChooser(intent, "Send Certificate Email"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareOrOpenFile(context: Context, file: File, mimeType: String, chooserTitle: String): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (viewIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(Intent.createChooser(viewIntent, chooserTitle))
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
