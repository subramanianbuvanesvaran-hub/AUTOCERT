package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.example.data.model.EmailDeliveryStatus
import com.example.data.model.ParticipantRecord
import com.example.data.model.ValidationStatus
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ParsedSpreadsheet(
    val fileName: String,
    val fileSizeBytes: Long,
    val headers: List<String>,
    val rawRows: List<List<String>>,
    val nameColIndex: Int,
    val emailColIndex: Int,
    val certTypeColIndex: Int
)

object SpreadsheetEngine {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun parseUri(context: Context, uri: Uri): Result<ParsedSpreadsheet> {
        return try {
            val (fileName, fileSize) = queryFileMeta(context, uri)
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext !in listOf("csv", "xlsx", "xls")) {
                return Result.failure(
                    IllegalArgumentException("Unsupported file format '.$ext'. Please upload .xlsx, .xls, or .csv.")
                )
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Unable to read selected spreadsheet file."))

            val table: List<List<String>> = when (ext) {
                "csv" -> parseCsv(ByteArrayInputStream(bytes))
                "xlsx" -> parseXlsx(bytes)
                "xls" -> {
                    // Attempt ZIP/OpenXML first (many .xls exports are XML/ZIP), otherwise parse TSV/CSV
                    if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                        parseXlsx(bytes)
                    } else {
                        parseDelimitedFallback(ByteArrayInputStream(bytes))
                    }
                }
                else -> emptyList()
            }

            val nonEmptyRows = table.filter { row -> row.any { it.isNotBlank() } }
            if (nonEmptyRows.isEmpty()) {
                return Result.failure(IllegalArgumentException("The uploaded spreadsheet is empty."))
            }

            val headers = nonEmptyRows.first().mapIndexed { idx, h ->
                h.trim().ifBlank { "Column ${idx + 1}" }
            }
            val dataRows = nonEmptyRows.drop(1)
            val (nameIdx, emailIdx, typeIdx) = detectColumns(headers)

            Result.success(
                ParsedSpreadsheet(
                    fileName = fileName,
                    fileSizeBytes = if (fileSize > 0) fileSize else bytes.size.toLong(),
                    headers = headers,
                    rawRows = dataRows,
                    nameColIndex = nameIdx,
                    emailColIndex = emailIdx,
                    certTypeColIndex = typeIdx
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun detectColumns(headers: List<String>): Triple<Int, Int, Int> {
        val lower = headers.map { it.lowercase() }
        val nameIdx = lower.indexOfFirst {
            it.contains("name") || it.contains("participant") || it.contains("student") || it.contains("recipient")
        }.takeIf { it >= 0 } ?: 0

        val emailIdx = lower.indexOfFirst {
            it.contains("email") || it.contains("e-mail") || it.contains("mail")
        }.takeIf { it >= 0 } ?: if (headers.size > 1) 1 else 0

        val typeIdx = lower.indexOfFirst {
            it.contains("type") || it.contains("certificate") || it.contains("award") || it.contains("category")
        }
        return Triple(nameIdx, emailIdx, typeIdx)
    }

    fun buildValidatedParticipants(
        userId: String,
        automationId: String,
        spreadsheet: ParsedSpreadsheet,
        nameColIndex: Int,
        emailColIndex: Int,
        certTypeColIndex: Int
    ): List<ParticipantRecord> {
        val seenEmails = mutableSetOf<String>()
        return spreadsheet.rawRows.mapIndexedNotNull { index, row ->
            if (row.all { it.isBlank() }) return@mapIndexedNotNull null
            val name = row.getOrNull(nameColIndex)?.trim().orEmpty()
            val email = row.getOrNull(emailColIndex)?.trim().orEmpty()
            val certType = if (certTypeColIndex >= 0) {
                row.getOrNull(certTypeColIndex)?.trim().orEmpty().ifBlank { "Participation" }
            } else {
                "Participation"
            }

            val customFields = buildMap<String, String> {
                spreadsheet.headers.forEachIndexed { colIdx, header ->
                    val valStr = row.getOrNull(colIdx)?.trim().orEmpty()
                    if (valStr.isNotEmpty()) {
                        val key = header.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_')
                        if (key.isNotEmpty()) put(key, valStr.take(200))
                    }
                }
            }

            val normalizedEmail = email.lowercase()
            val validation = when {
                name.isBlank() -> ValidationStatus.MISSING_NAME
                !EMAIL_REGEX.matches(email) -> ValidationStatus.INVALID_EMAIL
                !seenEmails.add(normalizedEmail) -> ValidationStatus.DUPLICATE
                else -> ValidationStatus.VALID
            }

            val docId = "p_${index + 1}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
            ParticipantRecord(
                id = docId,
                userId = userId,
                automationId = automationId,
                name = name,
                email = email,
                certificateType = certType,
                customFields = customFields,
                validationStatus = validation.name,
                excluded = false,
                certStatus = "PENDING",
                emailStatus = EmailDeliveryStatus.PENDING.name,
                idempotencyKey = "${automationId}_$docId"
            )
        }
    }

    fun revalidateParticipants(rows: List<ParticipantRecord>): List<ParticipantRecord> {
        val seenEmails = mutableSetOf<String>()
        return rows.map { row ->
            val normalizedEmail = row.email.trim().lowercase()
            val validation = when {
                row.name.isBlank() -> ValidationStatus.MISSING_NAME
                !EMAIL_REGEX.matches(row.email.trim()) -> ValidationStatus.INVALID_EMAIL
                !row.excluded && !seenEmails.add(normalizedEmail) -> ValidationStatus.DUPLICATE
                else -> {
                    if (!row.excluded) seenEmails.add(normalizedEmail)
                    ValidationStatus.VALID
                }
            }
            row.copy(validationStatus = validation.name)
        }
    }

    fun createSampleExcelFile(context: Context): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "AutoCert_Sample_Participants.xlsx")
        val rows = listOf(
            listOf("Participant Name", "Email Address", "Certificate Type", "Department"),
            listOf("Rahul Sharma", "rahul@example.com", "Participation", "Computer Science"),
            listOf("Priya Nair", "priya@example.com", "Winner", "Electronics"),
            listOf("Arjun Mehta", "arjun@example.com", "Appreciation", "Mechanical")
        )
        writeXlsx(file, rows)
        return file
    }

    fun createExcelReportFile(
        context: Context,
        projectName: String,
        participants: List<ParticipantRecord>
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = projectName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "Report" }
        val file = File(dir, "${safeName}_Report.xlsx")
        val rows = buildList {
            add(listOf("Participant Name", "Email Address", "Certificate Type", "Certificate File", "Validation", "Email Status", "Error Details"))
            participants.forEach { p ->
                add(
                    listOf(
                        p.name,
                        p.email,
                        p.certificateType,
                        p.certFileName.ifBlank { "—" },
                        p.validationStatus,
                        p.emailStatus,
                        p.errorDetails.ifBlank { "—" }
                    )
                )
            }
        }
        writeXlsx(file, rows)
        return file
    }

    fun createCsvExportFile(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.bufferedWriter().use { writer ->
            writer.appendLine(headers.joinToString(",") { escapeCsv(it) })
            rows.forEach { row ->
                writer.appendLine(row.joinToString(",") { escapeCsv(it) })
            }
        }
        return file
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun queryFileMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment ?: "participants.xlsx"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    private fun parseCsv(input: InputStream): List<List<String>> {
        val text = BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            .removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes && ch == '"' -> {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                }
                !inQuotes && ch == '"' -> inQuotes = true
                !inQuotes && ch == ',' -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                }
                !inQuotes && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(cell.toString())
                    cell.clear()
                    rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow)
        }
        return rows
    }

    private fun parseDelimitedFallback(input: InputStream): List<List<String>> {
        val text = BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            .removePrefix("\uFEFF")
        val delimiter = if (text.lineSequence().firstOrNull()?.contains('\t') == true) '\t' else ','
        if (delimiter == ',') return parseCsv(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))
        return text.lines().filter { it.isNotBlank() }.map { line ->
            line.split('\t').map { it.trim() }
        }
    }

    private fun parseXlsx(bytes: ByteArray): List<List<String>> {
        var sharedStringsBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase()
                if (name == "xl/sharedstrings.xml") {
                    sharedStringsBytes = zis.readBytes()
                } else if (name == "xl/worksheets/sheet1.xml" || (sheetBytes == null && name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))) {
                    sheetBytes = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetXml = sheetBytes ?: return emptyList()
        return parseSheetXml(sheetXml, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            current.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            list.add(current.toString())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val allRows = mutableListOf<MutableMap<Int, String>>()
        var currentRowMap: MutableMap<Int, String>? = null
        var currentColIdx = 0
        var currentType = ""
        var inValue = false
        var inInlineText = false
        val valueBuilder = StringBuilder()
        var maxCol = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            currentRowMap = mutableMapOf()
                            currentColIdx = 0
                        }
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            currentColIdx = if (!ref.isNullOrBlank()) colRefToIndex(ref) else currentColIdx
                            currentType = parser.getAttributeValue(null, "t") ?: ""
                            valueBuilder.clear()
                        }
                        "v" -> inValue = true
                        "t" -> inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) valueBuilder.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val raw = valueBuilder.toString()
                            val resolved = when (currentType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                                "b" -> if (raw == "1") "TRUE" else "FALSE"
                                else -> raw
                            }
                            currentRowMap?.put(currentColIdx, resolved)
                            if (currentColIdx + 1 > maxCol) maxCol = currentColIdx + 1
                            currentColIdx++
                        }
                        "row" -> {
                            currentRowMap?.let { allRows.add(it) }
                            currentRowMap = null
                        }
                    }
                }
            }
            event = parser.next()
        }

        return allRows.map { rowMap ->
            List(maxCol) { idx -> rowMap[idx].orEmpty() }
        }
    }

    private fun colRefToIndex(ref: String): Int {
        var result = 0
        for (ch in ref) {
            if (ch.isLetter()) {
                result = result * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else break
        }
        return (result - 1).coerceAtLeast(0)
    }

    private fun writeXlsx(target: File, rows: List<List<String>>) {
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="Participants" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val sheetBuilder = StringBuilder()
        sheetBuilder.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sheetBuilder.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            sheetBuilder.append("""<row r="${rIdx + 1}">""")
            row.forEachIndexed { cIdx, cellVal ->
                val ref = "${indexToColRef(cIdx)}${rIdx + 1}"
                val escaped = cellVal
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                sheetBuilder.append("""<c r="$ref" t="inlineStr"><is><t>$escaped</t></is></c>""")
            }
            sheetBuilder.append("</row>")
        }
        sheetBuilder.append("</sheetData></worksheet>")

        ZipOutputStream(FileOutputStream(target)).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rootRels)
            put("xl/workbook.xml", workbook)
            put("xl/_rels/workbook.xml.rels", workbookRels)
            put("xl/worksheets/sheet1.xml", sheetBuilder.toString())
        }
    }

    private fun indexToColRef(index: Int): String {
        var idx = index
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = idx / 26 - 1
        }
        return sb.toString()
    }
}
