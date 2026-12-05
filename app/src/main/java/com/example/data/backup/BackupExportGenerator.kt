package com.example.data.backup

import com.example.data.repository.FullBackupPayload
import com.example.domain.model.ExportRow
import com.example.domain.model.FinancialYearHelper
import com.example.domain.model.NoteModel
import com.example.security.EncryptedBackupEnvelope
import com.example.security.KeystoreCryptoManager
import com.squareup.moshi.Moshi
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class BackupFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    EXCEL(
        label = "Excel (.xlsx)",
        extension = "xlsx",
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    ),
    CSV(
        label = "CSV (.csv)",
        extension = "csv",
        mimeType = "text/csv"
    ),
    ENCRYPTED_JSON(
        label = "Encrypted Full Backup (.json)",
        extension = "anvikbackup.json",
        mimeType = "application/json"
    )
}

class BackupExportGenerator(
    private val cryptoManager: KeystoreCryptoManager
) {
    private val moshi: Moshi = Moshi.Builder().build()
    private val payloadAdapter = moshi.adapter(FullBackupPayload::class.java)
    private val envelopeAdapter = moshi.adapter(EncryptedBackupEnvelope::class.java)

    private val exportHeaders = listOf(
        "Client Name",
        "Trade Name",
        "Client Status",
        "Financial Year",
        "Month",
        "Return Type",
        "Filing Status",
        "Actual Filing Date",
        "Tax Period",
        "Remarks"
    )

    private val noteHeaders = listOf(
        "Note Title",
        "Note Description",
        "Linked Client",
        "Created Date & Time",
        "Last Updated"
    )

    fun buildBackupFileName(format: BackupFormat, timestampMillis: Long = System.currentTimeMillis()): String {
        val datePart = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestampMillis))
        return when (format) {
            BackupFormat.EXCEL -> "GST_Backup_$datePart.xlsx"
            BackupFormat.CSV -> "GST_Backup_$datePart.csv"
            BackupFormat.ENCRYPTED_JSON -> "GST_FullBackup_$datePart.anvikbackup.json"
        }
    }

    /**
     * Builds RFC-4180 CSV bytes with UTF-8 BOM.
     * STRICT SECURITY: Never includes GST Portal Password or E-Way Bill Portal Password.
     */
    fun generateCsvBytes(rows: List<ExportRow>): ByteArray {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Microsoft Excel compatibility
        sb.appendLine(exportHeaders.joinToString(",") { escapeCsvCell(it) })
        for (row in rows) {
            val values = listOf(
                row.clientName,
                row.tradeName,
                row.clientStatus,
                row.financialYear,
                row.month,
                row.returnType,
                row.filingStatus,
                row.actualFilingDate,
                row.taxPeriod,
                row.remarks
            )
            sb.appendLine(values.joinToString(",") { escapeCsvCell(it) })
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    /**
     * Builds a genuine OpenXML .xlsx workbook with styled Navy header row,
     * Sheet 1 ("GST Returns") with the exact 13 non-sensitive columns, and Sheet 2 ("My Notes").
     */
    fun generateXlsxBytes(rows: List<ExportRow>, notes: List<NoteModel>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml())
            writeZipEntry(zip, "_rels/.rels", buildRootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", buildStylesXml())
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildGstReturnsSheetXml(rows))
            writeZipEntry(zip, "xl/worksheets/sheet2.xml", buildNotesSheetXml(notes))
        }
        return out.toByteArray()
    }

    /**
     * Generates a PBKDF2-HMAC-SHA256 + AES-GCM-256 encrypted JSON backup containing
     * all clients (including credentials), monthly returns, audit history, and notes.
     */
    fun generateEncryptedBackupBytes(
        payload: FullBackupPayload,
        passphrase: CharArray
    ): ByteArray {
        val plaintextJson = payloadAdapter.toJson(payload)
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val envelope = cryptoManager.encryptBackupPayload(
            plaintextJson = plaintextJson,
            passphrase = passphrase,
            createdAtIso = isoFormatter.format(Date())
        )
        return envelopeAdapter.toJson(envelope).toByteArray(StandardCharsets.UTF_8)
    }

    fun parseAndDecryptBackupBytes(
        rawBytes: ByteArray,
        passphrase: CharArray
    ): FullBackupPayload {
        val jsonText = String(rawBytes, StandardCharsets.UTF_8)
        val envelope = envelopeAdapter.fromJson(jsonText)
            ?: throw IllegalArgumentException("Invalid backup file structure.")
        val decryptedJson = cryptoManager.decryptBackupPayload(envelope, passphrase)
        return payloadAdapter.fromJson(decryptedJson)
            ?: throw IllegalArgumentException("Corrupted backup payload after decryption.")
    }

    private fun escapeCsvCell(value: String): String {
        val sanitized = if (value.startsWith("=") || value.startsWith("@")) {
            "'$value"
        } else {
            value
        }
        val needsQuotes = sanitized.contains(',') ||
            sanitized.contains('"') ||
            sanitized.contains('\n') ||
            sanitized.contains('\r')
        return if (needsQuotes) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun xmlEscape(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t', '\n', '\r' -> sb.append(ch)
                else -> {
                    if (ch.code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun columnRef(colIndexZeroBased: Int): String {
        var n = colIndexZeroBased
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun buildContentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
            <Default Extension="xml" ContentType="application/xml"/>
            <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
            <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun buildRootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun buildWorkbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
            <sheets>
                <sheet name="GST Returns" sheetId="1" r:id="rId1"/>
                <sheet name="My Notes" sheetId="2" r:id="rId2"/>
            </sheets>
        </workbook>
    """.trimIndent()

    private fun buildWorkbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
            <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun buildStylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
            <fonts count="2">
                <font><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
            </fonts>
            <fills count="4">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FF0B2545"/><bgColor indexed="64"/></patternFill></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/><bgColor indexed="64"/></patternFill></fill>
            </fills>
            <borders count="2">
                <border><left/><right/><top/><bottom/><diagonal/></border>
                <border>
                    <left style="thin"><color rgb="FFCBD5E1"/></left>
                    <right style="thin"><color rgb="FFCBD5E1"/></right>
                    <top style="thin"><color rgb="FFCBD5E1"/></top>
                    <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
                    <diagonal/>
                </border>
            </borders>
            <cellStyleXfs count="1">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
            </cellStyleXfs>
            <cellXfs count="3">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
                <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
                <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1"/>
            </cellXfs>
        </styleSheet>
    """.trimIndent()

    private fun buildGstReturnsSheetXml(rows: List<ExportRow>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<cols>")
        val widths = listOf(24, 24, 14, 15, 14, 14, 16, 18, 18, 30)
        widths.forEachIndexed { idx, w ->
            sb.append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        sb.append("</cols>")
        sb.append("<sheetData>")

        // Header row
        sb.append("""<row r="1">""")
        exportHeaders.forEachIndexed { colIdx, header ->
            val ref = "${columnRef(colIdx)}1"
            sb.append("""<c r="$ref" s="1" t="inlineStr"><is><t>${xmlEscape(header)}</t></is></c>""")
        }
        sb.append("</row>")

        // Data rows
        rows.forEachIndexed { idx, row ->
            val rowNum = idx + 2
            val styleId = if (idx % 2 == 1) 2 else 0
            val cells = listOf(
                row.clientName,
                row.tradeName,
                row.clientStatus,
                row.financialYear,
                row.month,
                row.returnType,
                row.filingStatus,
                row.actualFilingDate,
                row.taxPeriod,
                row.remarks
            )
            sb.append("""<row r="$rowNum">""")
            cells.forEachIndexed { colIdx, value ->
                val ref = "${columnRef(colIdx)}$rowNum"
                val safeText = if (value.startsWith("=") || value.startsWith("@")) "'$value" else value
                sb.append("""<c r="$ref" s="$styleId" t="inlineStr"><is><t>${xmlEscape(safeText)}</t></is></c>""")
            }
            sb.append("</row>")
        }

        sb.append("</sheetData>")
        val lastRow = (rows.size + 1).coerceAtLeast(1)
        sb.append("""<autoFilter ref="A1:J$lastRow"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun buildNotesSheetXml(notes: List<NoteModel>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<cols>")
        val widths = listOf(28, 48, 24, 22, 22)
        widths.forEachIndexed { idx, w ->
            sb.append("""<col min="${idx + 1}" max="${idx + 1}" width="$w" customWidth="1"/>""")
        }
        sb.append("</cols>")
        sb.append("<sheetData>")

        sb.append("""<row r="1">""")
        noteHeaders.forEachIndexed { colIdx, header ->
            val ref = "${columnRef(colIdx)}1"
            sb.append("""<c r="$ref" s="1" t="inlineStr"><is><t>${xmlEscape(header)}</t></is></c>""")
        }
        sb.append("</row>")

        notes.forEachIndexed { idx, note ->
            val rowNum = idx + 2
            val styleId = if (idx % 2 == 1) 2 else 0
            val cells = listOf(
                note.title,
                note.description,
                note.linkedClientName ?: "General Note",
                FinancialYearHelper.formatDateTime(note.createdAt),
                FinancialYearHelper.formatDateTime(note.updatedAt)
            )
            sb.append("""<row r="$rowNum">""")
            cells.forEachIndexed { colIdx, value ->
                val ref = "${columnRef(colIdx)}$rowNum"
                val safeText = if (value.startsWith("=") || value.startsWith("@")) "'$value" else value
                sb.append("""<c r="$ref" s="$styleId" t="inlineStr"><is><t>${xmlEscape(safeText)}</t></is></c>""")
            }
            sb.append("</row>")
        }

        sb.append("</sheetData>")
        val lastRow = (notes.size + 1).coerceAtLeast(1)
        sb.append("""<autoFilter ref="A1:E$lastRow"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }
}
