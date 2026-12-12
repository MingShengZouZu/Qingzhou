package com.smbbrowser.plugin.office

import com.smbbrowser.plugin.office.OfficeDocument
import com.smbbrowser.plugin.office.OfficeDocumentParser
import com.smbbrowser.plugin.office.OfficeHtmlRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class OfficeDocumentParserUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parseDocx_extractsHeadingsParagraphsAndTables() {
        val file = createZipFile(
            "sample.docx",
            mapOf(
                "word/styles.xml" to """
                    <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                      <w:style w:type="paragraph" w:styleId="Heading1">
                        <w:name w:val="heading 1"/>
                      </w:style>
                    </w:styles>
                """.trimIndent(),
                "word/document.xml" to """
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                      <w:body>
                        <w:p>
                          <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                          <w:r><w:t>轻舟测试标题</w:t></w:r>
                        </w:p>
                        <w:p>
                          <w:r><w:rPr><w:b/></w:rPr><w:t>加粗正文</w:t></w:r>
                        </w:p>
                        <w:tbl>
                          <w:tr>
                            <w:tc><w:tcPr><w:gridSpan w:val="2"/></w:tcPr><w:p><w:r><w:t>合并表头</w:t></w:r></w:p></w:tc>
                          </w:tr>
                          <w:tr>
                            <w:tc><w:p><w:r><w:t>A1</w:t></w:r></w:p></w:tc>
                            <w:tc><w:p><w:r><w:t>B1</w:t></w:r></w:p></w:tc>
                          </w:tr>
                        </w:tbl>
                      </w:body>
                    </w:document>
                """.trimIndent(),
            ),
        )

        val doc = OfficeDocumentParser.parse(file) as OfficeDocument.Word
        assertEquals(2, doc.paragraphCount)
        assertEquals(1, doc.tableCount)
        assertTrue(doc.htmlBody.contains("<h1>轻舟测试标题</h1>"))
        assertTrue(doc.htmlBody.contains("font-weight:600;"))
        assertTrue(doc.htmlBody.contains("colspan=\"2\""))

        val html = OfficeHtmlRenderer.renderWordHtml(doc, darkTheme = true)
        assertTrue(html.contains("轻舟测试标题"))
    }

    @Test
    fun parseXlsx_extractsSharedStringsAndMergedCells() {
        val file = createZipFile(
            "budget.xlsx",
            mapOf(
                "xl/workbook.xml" to """
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets>
                        <sheet name="年度预算" sheetId="1" r:id="rId1"/>
                      </sheets>
                    </workbook>
                """.trimIndent(),
                "xl/_rels/workbook.xml.rels" to """
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Target="worksheets/sheet1.xml"/>
                    </Relationships>
                """.trimIndent(),
                "xl/sharedStrings.xml" to """
                    <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <si><t>项目</t></si>
                      <si><t>金额</t></si>
                    </sst>
                """.trimIndent(),
                "xl/worksheets/sheet1.xml" to """
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1">
                          <c r="A1" t="s"><v>0</v></c>
                          <c r="B1" t="s"><v>1</v></c>
                        </row>
                        <row r="2">
                          <c r="A2" t="inlineStr"><is><t>NAS 硬盘</t></is></c>
                          <c r="B2"><v>1299</v></c>
                        </row>
                      </sheetData>
                      <mergeCells count="1">
                        <mergeCell ref="A3:B3"/>
                      </mergeCells>
                    </worksheet>
                """.trimIndent(),
            ),
        )

        val doc = OfficeDocumentParser.parse(file) as OfficeDocument.Spreadsheet
        assertEquals(1, doc.sheets.size)
        val sheet = doc.sheets[0]
        assertEquals("年度预算", sheet.name)
        assertEquals("项目", sheet.rows[0][0].text)
        assertEquals("金额", sheet.rows[0][1].text)
        assertEquals("NAS 硬盘", sheet.rows[1][0].text)
        assertEquals("1299", sheet.rows[1][1].text)
        assertEquals(2, sheet.rows[2][0].colSpan)
        assertTrue(sheet.rows[2][1].hiddenByMerge)
    }

    @Test
    fun parsePptx_extractsSlidesAspectAndOutline() {
        val file = createZipFile(
            "deck.pptx",
            mapOf(
                "ppt/presentation.xml" to """
                    <p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <p:sldIdLst>
                        <p:sldId id="256" r:id="rId1"/>
                      </p:sldIdLst>
                      <p:sldSz cx="12192000" cy="6858000"/>
                    </p:presentation>
                """.trimIndent(),
                "ppt/_rels/presentation.xml.rels" to """
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Target="slides/slide1.xml"/>
                    </Relationships>
                """.trimIndent(),
                "ppt/slides/slide1.xml" to """
                    <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                           xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <p:cSld>
                        <p:spTree>
                          <p:sp>
                            <p:spPr>
                              <a:xfrm>
                                <a:off x="609600" y="685800"/>
                                <a:ext cx="10972800" cy="1371600"/>
                              </a:xfrm>
                            </p:spPr>
                            <p:txBody>
                              <a:p><a:r><a:rPr sz="3200" b="1"/><a:t>轻舟 2.0 发布</a:t></a:r></a:p>
                            </p:txBody>
                          </p:sp>
                        </p:spTree>
                      </p:cSld>
                    </p:sld>
                """.trimIndent(),
            ),
        )

        val doc = OfficeDocumentParser.parse(file) as OfficeDocument.Presentation
        assertEquals(1, doc.slides.size)
        assertTrue(doc.aspectRatio in 1.77f..1.78f)
        assertEquals(listOf("轻舟 2.0 发布"), doc.slides[0].outlineLines)
        val html = OfficeHtmlRenderer.renderPptSlideHtml(doc.slides[0], doc.aspectRatio, darkTheme = false)
        assertTrue(html.contains("轻舟 2.0 发布"))
    }

    @Test
    fun parseCsvAndLegacyBinary_handledCleanly() {
        val csvFile = tempFolder.newFile("data.csv")
        csvFile.writeText("Name,Note\n\"Alpha, Inc.\",\"Line \"\"1\"\"\"", Charsets.UTF_8)
        val spread = OfficeDocumentParser.parse(csvFile) as OfficeDocument.Spreadsheet
        assertTrue(spread.isCsv)
        assertEquals("Alpha, Inc.", spread.sheets[0].rows[1][0].text)
        assertEquals("Line \"1\"", spread.sheets[0].rows[1][1].text)

        val legacy = tempFolder.newFile("old.doc")
        legacy.writeBytes(byteArrayOf(0xD0.toByte(), 0xCF.toByte()))
        val parsed = OfficeDocumentParser.parse(legacy)
        assertTrue(parsed is OfficeDocument.LegacyBinary)
    }

    private fun createZipFile(name: String, entries: Map<String, String>): File {
        val file = tempFolder.newFile(name)
        ZipOutputStream(FileOutputStream(file)).use { zos ->
            entries.forEach { (path, content) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return file
    }
}
