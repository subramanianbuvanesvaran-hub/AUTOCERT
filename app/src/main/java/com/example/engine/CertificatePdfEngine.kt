package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.AutomationProject
import com.example.data.model.ParticipantRecord
import com.example.data.model.TemplateSourceType
import com.example.data.model.TextMappingField
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object CertificatePdfEngine {

    private const val PAGE_WIDTH = 842
    private const val PAGE_HEIGHT = 595

    fun resolveVariables(
        templateText: String,
        automation: AutomationProject,
        participant: ParticipantRecord?
    ): String {
        var out = templateText
            .replace("{{PARTICIPANT_NAME}}", participant?.name?.ifBlank { "Participant Name" } ?: "Participant Name")
            .replace("{{EVENT_NAME}}", automation.eventName.ifBlank { automation.projectName.ifBlank { "Annual Event" } })
            .replace("{{ORGANIZATION_NAME}}", automation.organizationName.ifBlank { "AutoCert Organization" })
            .replace("{{EVENT_DATE}}", automation.eventDate.ifBlank { "December 18, 2026" })
            .replace("{{CERTIFICATE_TYPE}}", participant?.certificateType?.ifBlank { "Participation" } ?: "Participation")

        participant?.customFields?.forEach { (key, value) ->
            out = out.replace("{{$key}}", value)
        }
        return out
    }

    fun loadTemplateBitmap(
        context: Context,
        sourceType: TemplateSourceType,
        uriOrKey: String,
        targetWidth: Int = 1684,
        targetHeight: Int = 1190
    ): Bitmap {
        when (sourceType) {
            TemplateSourceType.BUILTIN -> {
                val resId = when (uriOrKey.lowercase()) {
                    "winner" -> R.drawable.img_tpl_winner
                    "appreciation" -> R.drawable.img_tpl_appreciation
                    else -> R.drawable.img_tpl_participation
                }
                val bmp = BitmapFactory.decodeResource(context.resources, resId)
                if (bmp != null) {
                    return Bitmap.createScaledBitmap(bmp, targetWidth, targetHeight, true)
                }
            }
            TemplateSourceType.CUSTOM_IMAGE -> {
                if (uriOrKey.isNotBlank()) {
                    runCatching {
                        val parsed = Uri.parse(uriOrKey)
                        val stream = if (parsed.scheme == "file" || uriOrKey.startsWith("/")) {
                            File(parsed.path ?: uriOrKey).inputStream()
                        } else {
                            context.contentResolver.openInputStream(parsed)
                        }
                        stream?.use { BitmapFactory.decodeStream(it) }?.let { decoded ->
                            return Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true)
                        }
                    }
                }
            }
            TemplateSourceType.CUSTOM_PDF -> {
                if (uriOrKey.isNotBlank()) {
                    runCatching {
                        val parsed = Uri.parse(uriOrKey)
                        val pfd = if (parsed.scheme == "file" || uriOrKey.startsWith("/")) {
                            ParcelFileDescriptor.open(File(parsed.path ?: uriOrKey), ParcelFileDescriptor.MODE_READ_ONLY)
                        } else {
                            context.contentResolver.openFileDescriptor(parsed, "r")
                        }
                        pfd?.use { descriptor ->
                            PdfRenderer(descriptor).use { renderer ->
                                if (renderer.pageCount > 0) {
                                    renderer.openPage(0).use { page ->
                                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(Color.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        return bmp
                                    }
                                }
                            }
                        }
                    }
                }
            }
            TemplateSourceType.CUSTOM_TEXT -> {
                return createVectorTextTemplateBitmap(targetWidth, targetHeight)
            }
        }
        return createVectorTextTemplateBitmap(targetWidth, targetHeight)
    }

    private fun createVectorTextTemplateBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#F8FAFC"))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111315")
            style = Paint.Style.STROKE
            strokeWidth = 14f
        }
        canvas.drawRect(32f, 32f, width - 32f, height - 32f, borderPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00D68F")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRect(52f, 52f, width - 52f, height - 52f, accentPaint)

        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D7193F")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(76f, 76f, 10f, cornerPaint)
        canvas.drawCircle(width - 76f, 76f, 10f, cornerPaint)
        canvas.drawCircle(76f, height - 76f, 10f, cornerPaint)
        canvas.drawCircle(width - 76f, height - 76f, 10f, cornerPaint)
        return bmp
    }

    fun generateCertificatePdf(
        context: Context,
        automation: AutomationProject,
        participant: ParticipantRecord,
        mappings: List<TextMappingField>
    ): Result<File> {
        return try {
            val dir = File(context.filesDir, "certificates/${automation.id}").apply { mkdirs() }
            val safeName = participant.name
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .trim('_')
                .ifBlank { "Participant" }
            val fileName = "${safeName}_${participant.id.takeLast(4)}.pdf"
            val pdfFile = File(dir, fileName)

            val bgBitmap = loadTemplateBitmap(
                context = context,
                sourceType = automation.templateSourceEnum(),
                uriOrKey = automation.templateUriOrKey,
                targetWidth = PAGE_WIDTH * 2,
                targetHeight = PAGE_HEIGHT * 2
            )

            val poppinsTypeface = runCatching { ResourcesCompat.getFont(context, R.font.poppins) }.getOrNull()
            val interTypeface = runCatching { ResourcesCompat.getFont(context, R.font.inter) }.getOrNull()

            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawBitmap(bgBitmap, null, Rect(0, 0, PAGE_WIDTH, PAGE_HEIGHT), null)

            mappings.forEach { field ->
                val resolvedText = resolveVariables(field.placeholder, automation, participant)
                val baseTypeface = when (field.fontFamily.lowercase()) {
                    "poppins" -> poppinsTypeface ?: Typeface.DEFAULT
                    "serif" -> Typeface.SERIF
                    "monospace" -> Typeface.MONOSPACE
                    else -> interTypeface ?: Typeface.SANS_SERIF
                }
                val styleFlags = when {
                    field.bold && field.italic -> Typeface.BOLD_ITALIC
                    field.bold -> Typeface.BOLD
                    field.italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(baseTypeface, styleFlags)
                    textSize = field.fontSizeSp.toFloat() * 0.92f
                    color = parseSafeColor(field.colorHex)
                    letterSpacing = (field.letterSpacing / 12.0).toFloat()
                    textAlign = when (field.alignment.uppercase()) {
                        "LEFT" -> Paint.Align.LEFT
                        "RIGHT" -> Paint.Align.RIGHT
                        else -> Paint.Align.CENTER
                    }
                }
                val x = (field.xPercent.toFloat().coerceIn(0.05f, 0.95f)) * PAGE_WIDTH
                val y = (field.yPercent.toFloat().coerceIn(0.08f, 0.94f)) * PAGE_HEIGHT
                drawWrappedLine(canvas, resolvedText, x, y, paint, PAGE_WIDTH * 0.8f)
            }

            pdfDoc.finishPage(page)
            FileOutputStream(pdfFile).use { fos -> pdfDoc.writeTo(fos) }
            pdfDoc.close()
            bgBitmap.recycle()

            Result.success(pdfFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawWrappedLine(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        paint: TextPaint,
        maxWidth: Float
    ) {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())

        val lineHeight = paint.fontSpacing
        var y = startY - ((lines.size - 1) * lineHeight / 2f)
        for (line in lines) {
            canvas.drawText(line, x, y, paint)
            y += lineHeight
        }
    }

    fun renderPdfPreviewBitmap(pdfPath: String): Bitmap? {
        val file = File(pdfPath)
        if (!file.exists()) return null
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount > 0) {
                        renderer.openPage(0).use { page ->
                            val bmp = Bitmap.createBitmap(1263, 892, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    } else null
                }
            }
        }.getOrNull()
    }

    fun createCertificatesZip(
        context: Context,
        zipName: String,
        pdfPaths: List<String>
    ): Result<File> {
        return try {
            val dir = File(context.filesDir, "exports").apply { mkdirs() }
            val safeZip = zipName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "Certificates" }
            val zipFile = File(dir, "${safeZip}.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                pdfPaths.distinct().forEach { path ->
                    val file = File(path)
                    if (file.exists()) {
                        zos.putNextEntry(ZipEntry(file.name))
                        file.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
            Result.success(zipFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseSafeColor(hex: String): Int = try {
        Color.parseColor(hex)
    } catch (_: Exception) {
        Color.parseColor("#111315")
    }
}
