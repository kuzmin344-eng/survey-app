package com.example.surveyapp

import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Генерирует валидный .xlsx файл (Office Open XML) без сторонних библиотек,
 * используя только стандартный java.util.zip. Это делает сборку максимально
 * стабильной — нет риска конфликтов зависимостей (например, Apache POI плохо
 * работает на Android из-за отсутствия части java.awt / javax.xml классов).
 */
object XlsxWriter {

    private fun escape(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun columnLetter(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = i / 26 - 1
        }
        return sb.toString()
    }

    /**
     * responses: массив JSONObject, каждый содержит "_timestamp" и ответы на вопросы.
     * Возвращает готовые байты .xlsx файла с листом "Результаты".
     */
    fun build(responses: JSONArray): ByteArray {
        // Собираем заголовки: сначала дата/время, затем все встреченные вопросы по порядку появления
        val headers = LinkedHashSet<String>()
        headers.add("Дата и время")
        for (i in 0 until responses.length()) {
            val obj = responses.getJSONObject(i)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k != "_timestamp") headers.add(k)
            }
        }
        val headerList = headers.toList()

        val sheetXml = StringBuilder()
        sheetXml.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sheetXml.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sheetXml.append("<sheetData>")

        // Строка заголовков (жирный стиль s=\"1\")
        sheetXml.append("<row r=\"1\">")
        for ((colIdx, header) in headerList.withIndex()) {
            val ref = "${columnLetter(colIdx)}1"
            sheetXml.append("<c r=\"$ref\" t=\"inlineStr\" s=\"1\"><is><t xml:space=\"preserve\">${escape(header)}</t></is></c>")
        }
        sheetXml.append("</row>")

        // Строки данных
        for (i in 0 until responses.length()) {
            val obj = responses.getJSONObject(i)
            val rowNum = i + 2
            sheetXml.append("<row r=\"$rowNum\">")
            for ((colIdx, header) in headerList.withIndex()) {
                val value: String = if (header == "Дата и время") {
                    obj.optString("_timestamp", "")
                } else {
                    obj.optString(header, "")
                }
                val ref = "${columnLetter(colIdx)}$rowNum"
                sheetXml.append("<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${escape(value)}</t></is></c>")
            }
            sheetXml.append("</row>")
        }

        sheetXml.append("</sheetData>")
        sheetXml.append("</worksheet>")

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="Результаты" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2">
<font><sz val="11"/><name val="Calibri"/></font>
<font><sz val="11"/><name val="Calibri"/><b/></font>
</fonts>
<fills count="1"><fill><patternFill patternType="none"/></fill></fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="2">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
</cellXfs>
</styleSheet>"""

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun writeEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            writeEntry("[Content_Types].xml", contentTypes)
            writeEntry("_rels/.rels", rootRels)
            writeEntry("xl/workbook.xml", workbookXml)
            writeEntry("xl/_rels/workbook.xml.rels", workbookRels)
            writeEntry("xl/styles.xml", stylesXml)
            writeEntry("xl/worksheets/sheet1.xml", sheetXml.toString())
        }
        return out.toByteArray()
    }
}
