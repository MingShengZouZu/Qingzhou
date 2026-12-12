package com.smbbrowser.plugin.office

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

sealed class OfficeDocument {
    data class Word(
        val htmlBody: String,
        val paragraphCount: Int,
        val tableCount: Int,
        val imageCount: Int,
    ) : OfficeDocument()

    data class Spreadsheet(
        val sheets: List<ExcelSheet>,
        val isCsv: Boolean = false,
    ) : OfficeDocument()

    data class Presentation(
        val slides: List<PptSlide>,
        val aspectRatio: Float,
    ) : OfficeDocument()

    data class LegacyBinary(
        val extension: String,
    ) : OfficeDocument()
}

data class ExcelCell(
    val text: String,
    val bgHex: String? = null,
    val fgHex: String? = null,
    val bold: Boolean = false,
    val align: String = "left",
    val colSpan: Int = 1,
    val rowSpan: Int = 1,
    val hiddenByMerge: Boolean = false,
)

data class ExcelSheet(
    val name: String,
    val rows: List<List<ExcelCell>>,
    val totalRows: Int,
    val totalCols: Int,
    val truncated: Boolean = false,
)

data class PptTextRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val colorHex: String? = null,
    val fontSizePt: Float? = null,
)

data class PptParagraph(
    val runs: List<PptTextRun>,
    val align: String = "left",
    val bullet: Boolean = false,
)

sealed class PptElement {
    abstract val leftPct: Float
    abstract val topPct: Float
    abstract val widthPct: Float
    abstract val heightPct: Float

    data class TextBox(
        override val leftPct: Float,
        override val topPct: Float,
        override val widthPct: Float,
        override val heightPct: Float,
        val fillHex: String?,
        val paragraphs: List<PptParagraph>,
    ) : PptElement()

    data class Picture(
        override val leftPct: Float,
        override val topPct: Float,
        override val widthPct: Float,
        override val heightPct: Float,
        val dataUri: String,
    ) : PptElement()

    data class Table(
        override val leftPct: Float,
        override val topPct: Float,
        override val widthPct: Float,
        override val heightPct: Float,
        val rows: List<List<String>>,
    ) : PptElement()
}

data class PptSlide(
    val index: Int,
    val backgroundHex: String?,
    val backgroundImageUri: String?,
    val elements: List<PptElement>,
    val outlineLines: List<String>,
)

/**
 * Pure Kotlin/JVM OOXML & CSV/TSV parser with zero heavy dependencies.
 * Supports .docx, .xlsx, .pptx, .csv, .tsv and gracefully detects legacy .doc/.xls/.ppt.
 */
object OfficeDocumentParser {

    private const val MAX_EXCEL_ROWS = 1200
    private const val MAX_EXCEL_COLS = 50
    private const val MAX_EMBEDDED_IMAGE_BYTES = 2 * 1024 * 1024 // 2 MB per image safety cap

    fun parse(file: File, fileName: String = file.name): OfficeDocument {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "docx" -> parseDocx(file)
            "xlsx" -> parseXlsx(file)
            "pptx" -> parsePptx(file)
            "csv" -> parseDelimited(file, ',')
            "tsv" -> parseDelimited(file, '\t')
            "doc", "xls", "ppt" -> OfficeDocument.LegacyBinary(ext)
            else -> throw IllegalArgumentException("不支持的办公文档格式: .$ext")
        }
    }

    // -------------------------------------------------------------------------
    // WORD (.docx)
    // -------------------------------------------------------------------------

    private data class DocxStyle(
        val headingLevel: Int? = null,
        val align: String? = null,
        val bold: Boolean = false,
        val colorHex: String? = null,
        val fontSizePx: Float? = null,
    )

    private fun parseDocx(file: File): OfficeDocument.Word {
        ZipFile(file).use { zip ->
            val rels = readRelationships(zip, "word/_rels/document.xml.rels", "word/")
            val styles = readDocxStyles(zip)
            val numberingBullets = readDocxNumbering(zip)

            val docEntry = zip.getEntry("word/document.xml")
                ?: throw IllegalStateException("无效的 Word 文档（缺少 document.xml）")
            val doc = parseXml(zip.getInputStream(docEntry))
            val body = doc.documentElement.firstChildByLocalName("body")
                ?: throw IllegalStateException("Word 文档缺少正文节点")

            val html = StringBuilder(8192)
            var paragraphCount = 0
            var tableCount = 0
            var imageCount = 0
            val imageCache = HashMap<String, String>()

            for (node in body.childElements()) {
                when (node.localNameSafe()) {
                    "p" -> {
                        paragraphCount++
                        val (pHtml, imgs) = renderDocxParagraph(node, rels, styles, numberingBullets, zip, imageCache)
                        imageCount += imgs
                        html.append(pHtml)
                    }
                    "tbl" -> {
                        tableCount++
                        val (tHtml, imgs) = renderDocxTable(node, rels, styles, numberingBullets, zip, imageCache)
                        imageCount += imgs
                        html.append(tHtml)
                    }
                }
            }

            return OfficeDocument.Word(
                htmlBody = html.toString(),
                paragraphCount = paragraphCount,
                tableCount = tableCount,
                imageCount = imageCount,
            )
        }
    }

    private fun readDocxStyles(zip: ZipFile): Map<String, DocxStyle> {
        val entry = zip.getEntry("word/styles.xml") ?: return emptyMap()
        val doc = runCatching { parseXml(zip.getInputStream(entry)) }.getOrNull() ?: return emptyMap()
        val map = HashMap<String, DocxStyle>()
        for (styleEl in doc.documentElement.childElements().filter { it.localNameSafe() == "style" }) {
            val id = styleEl.attrLocal("styleId") ?: continue
            val nameVal = styleEl.firstChildByLocalName("name")?.attrLocal("val").orEmpty()
            val pPr = styleEl.firstChildByLocalName("pPr")
            val rPr = styleEl.firstChildByLocalName("rPr")
            val outlineLvl = pPr?.firstChildByLocalName("outlineLvl")?.attrLocal("val")?.toIntOrNull()
            val headingLevel = when {
                outlineLvl != null && outlineLvl in 0..5 -> outlineLvl + 1
                nameVal.startsWith("heading ", ignoreCase = true) ->
                    nameVal.substringAfter(' ').trim().toIntOrNull()?.coerceIn(1, 6)
                id.startsWith("Heading", ignoreCase = true) ->
                    id.removePrefix("Heading").removePrefix("heading").toIntOrNull()?.coerceIn(1, 6)
                nameVal.equals("Title", ignoreCase = true) || id.equals("Title", ignoreCase = true) -> 1
                nameVal.equals("Subtitle", ignoreCase = true) -> 2
                else -> null
            }
            val align = mapWordAlign(pPr?.firstChildByLocalName("jc")?.attrLocal("val"))
            val bold = rPr?.firstChildByLocalName("b")?.let { it.attrLocal("val") != "0" && it.attrLocal("val") != "false" } ?: false
            val colorHex = normalizeHexColor(rPr?.firstChildByLocalName("color")?.attrLocal("val"))
            val szHalfPt = rPr?.firstChildByLocalName("sz")?.attrLocal("val")?.toFloatOrNull()
            map[id] = DocxStyle(
                headingLevel = headingLevel,
                align = align,
                bold = bold,
                colorHex = colorHex,
                fontSizePx = szHalfPt?.let { (it / 2f) * 1.33f },
            )
        }
        return map
    }

    private fun readDocxNumbering(zip: ZipFile): Map<String, Boolean> {
        val entry = zip.getEntry("word/numbering.xml") ?: return emptyMap()
        val doc = runCatching { parseXml(zip.getInputStream(entry)) }.getOrNull() ?: return emptyMap()
        val abstractOrdered = HashMap<String, Boolean>()
        val numIdOrdered = HashMap<String, Boolean>()
        for (el in doc.documentElement.childElements()) {
            when (el.localNameSafe()) {
                "abstractNum" -> {
                    val aid = el.attrLocal("abstractNumId") ?: continue
                    val lvl = el.firstChildByLocalName("lvl")
                    val fmt = lvl?.firstChildByLocalName("numFmt")?.attrLocal("val").orEmpty()
                    abstractOrdered[aid] = fmt != "bullet" && fmt.isNotEmpty()
                }
                "num" -> {
                    val nid = el.attrLocal("numId") ?: continue
                    val aid = el.firstChildByLocalName("abstractNumId")?.attrLocal("val") ?: continue
                    numIdOrdered[nid] = abstractOrdered[aid] ?: false
                }
            }
        }
        return numIdOrdered
    }

    private fun renderDocxParagraph(
        p: Element,
        rels: Map<String, String>,
        styles: Map<String, DocxStyle>,
        numberingOrdered: Map<String, Boolean>,
        zip: ZipFile,
        imageCache: MutableMap<String, String>,
    ): Pair<String, Int> {
        val pPr = p.firstChildByLocalName("pPr")
        val styleId = pPr?.firstChildByLocalName("pStyle")?.attrLocal("val")
        val style = styleId?.let { styles[it] }
        val align = mapWordAlign(pPr?.firstChildByLocalName("jc")?.attrLocal("val")) ?: style?.align
        val numPr = pPr?.firstChildByLocalName("numPr")
        val numId = numPr?.firstChildByLocalName("numId")?.attrLocal("val")
        val ilvl = numPr?.firstChildByLocalName("ilvl")?.attrLocal("val")?.toIntOrNull() ?: 0
        val leftIndentPx = pPr?.firstChildByLocalName("ind")?.attrLocal("left")?.toFloatOrNull()?.let { it / 20f * 1.1f } ?: 0f

        val inner = StringBuilder()
        var imageCount = 0

        for (child in p.childElements()) {
            when (child.localNameSafe()) {
                "r" -> {
                    val (rHtml, imgs) = renderDocxRun(child, rels, style, zip, imageCache)
                    imageCount += imgs
                    inner.append(rHtml)
                }
                "hyperlink" -> {
                    val rId = child.attrLocal("id")
                    val target = rId?.let { rels[it] }
                    val linkInner = StringBuilder()
                    for (sub in child.childElements().filter { it.localNameSafe() == "r" }) {
                        val (rHtml, imgs) = renderDocxRun(sub, rels, style, zip, imageCache)
                        imageCount += imgs
                        linkInner.append(rHtml)
                    }
                    if (!target.isNullOrBlank() && (target.startsWith("http://") || target.startsWith("https://"))) {
                        inner.append("<a href=\"${escapeHtml(target)}\">$linkInner</a>")
                    } else {
                        inner.append(linkInner)
                    }
                }
            }
        }

        if (inner.isEmpty()) {
            return "<p class=\"empty-p\">&nbsp;</p>\n" to imageCount
        }

        val tag = when (style?.headingLevel) {
            1 -> "h1"
            2 -> "h2"
            3 -> "h3"
            4, 5, 6 -> "h4"
            else -> "p"
        }

        val css = StringBuilder()
        if (align != null) css.append("text-align:$align;")
        val totalLeft = (if (numId != null) (ilvl + 1) * 18f else 0f) + leftIndentPx.coerceAtMost(96f)
        if (totalLeft > 2f) css.append("padding-left:${totalLeft.toInt()}px;")

        val listPrefix = if (numId != null) {
            val ordered = numberingOrdered[numId] == true
            if (ordered) "<span class=\"list-mark\">▪</span> " else "<span class=\"list-mark\">•</span> "
        } else ""

        val styleAttr = if (css.isNotEmpty()) " style=\"$css\"" else ""
        return "<$tag$styleAttr>$listPrefix$inner</$tag>\n" to imageCount
    }

    private fun renderDocxRun(
        run: Element,
        rels: Map<String, String>,
        paraStyle: DocxStyle?,
        zip: ZipFile,
        imageCache: MutableMap<String, String>,
    ): Pair<String, Int> {
        val rPr = run.firstChildByLocalName("rPr")
        val bold = rPr?.firstChildByLocalName("b")?.let { it.attrLocal("val") != "0" && it.attrLocal("val") != "false" }
            ?: (paraStyle?.bold == true && paraStyle.headingLevel == null)
        val italic = rPr?.firstChildByLocalName("i")?.let { it.attrLocal("val") != "0" && it.attrLocal("val") != "false" } ?: false
        val underline = rPr?.firstChildByLocalName("u")?.let { it.attrLocal("val") != "none" } ?: false
        val strike = rPr?.firstChildByLocalName("strike")?.let { it.attrLocal("val") != "0" && it.attrLocal("val") != "false" } ?: false
        val vertAlign = rPr?.firstChildByLocalName("vertAlign")?.attrLocal("val")
        val colorHex = normalizeHexColor(rPr?.firstChildByLocalName("color")?.attrLocal("val")) ?: paraStyle?.colorHex
        val bgHex = normalizeHexColor(rPr?.firstChildByLocalName("shd")?.attrLocal("fill"))
        val szHalfPt = rPr?.firstChildByLocalName("sz")?.attrLocal("val")?.toFloatOrNull()
        val fontSizePx = szHalfPt?.let { (it / 2f) * 1.33f }

        val content = StringBuilder()
        var imageCount = 0

        for (child in run.childElements()) {
            when (child.localNameSafe()) {
                "t" -> content.append(escapeHtml(child.textContent.orEmpty()))
                "tab" -> content.append("&emsp;")
                "br", "cr" -> content.append("<br/>")
                "drawing", "pict" -> {
                    val blip = child.findDescendantByLocalName("blip")
                    val embedId = blip?.attrLocal("embed") ?: child.findDescendantByLocalName("imagedata")?.attrLocal("id")
                    val targetPath = embedId?.let { rels[it] }
                    if (targetPath != null) {
                        val dataUri = loadZipImageDataUri(zip, targetPath, imageCache)
                        if (dataUri != null) {
                            imageCount++
                            content.append("<img class=\"doc-img\" src=\"$dataUri\" alt=\"image\"/>")
                        }
                    }
                }
            }
        }

        if (content.isEmpty()) return "" to imageCount

        val css = StringBuilder()
        if (bold) css.append("font-weight:600;")
        if (italic) css.append("font-style:italic;")
        if (underline && strike) css.append("text-decoration:underline line-through;")
        else if (underline) css.append("text-decoration:underline;")
        else if (strike) css.append("text-decoration:line-through;")
        if (colorHex != null && colorHex != "000000" && colorHex != "0D0D0D") {
            css.append("color:#$colorHex;")
        }
        if (bgHex != null && bgHex != "FFFFFF") {
            css.append("background-color:#$bgHex;padding:0 2px;border-radius:3px;")
        }
        if (fontSizePx != null && paraStyle?.headingLevel == null) {
            val clamped = fontSizePx.coerceIn(11f, 34f)
            if (clamped !in 13.5f..16.5f) {
                css.append("font-size:${"%.1f".format(Locale.US, clamped)}px;")
            }
        }

        var wrapped = if (css.isNotEmpty()) "<span style=\"$css\">$content</span>" else content.toString()
        if (vertAlign == "superscript") wrapped = "<sup>$wrapped</sup>"
        else if (vertAlign == "subscript") wrapped = "<sub>$wrapped</sub>"
        return wrapped to imageCount
    }

    private fun renderDocxTable(
        tbl: Element,
        rels: Map<String, String>,
        styles: Map<String, DocxStyle>,
        numberingOrdered: Map<String, Boolean>,
        zip: ZipFile,
        imageCache: MutableMap<String, String>,
    ): Pair<String, Int> {
        val rows = tbl.childElements().filter { it.localNameSafe() == "tr" }
        if (rows.isEmpty()) return "" to 0

        data class RawCell(
            val html: String,
            val colSpan: Int,
            val vMerge: String?, // "restart" or "continue" or null
            val bgHex: String?,
            var rowSpan: Int = 1,
            var skip: Boolean = false,
        )

        val grid = mutableListOf<MutableList<RawCell>>()
        var imageCount = 0

        for (tr in rows) {
            val rowCells = mutableListOf<RawCell>()
            for (tc in tr.childElements().filter { it.localNameSafe() == "tc" }) {
                val tcPr = tc.firstChildByLocalName("tcPr")
                val gridSpan = tcPr?.firstChildByLocalName("gridSpan")?.attrLocal("val")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val vMergeEl = tcPr?.firstChildByLocalName("vMerge")
                val vMerge = when {
                    vMergeEl == null -> null
                    vMergeEl.attrLocal("val") == "restart" -> "restart"
                    else -> "continue"
                }
                val bgHex = normalizeHexColor(tcPr?.firstChildByLocalName("shd")?.attrLocal("fill"))
                val cellHtml = StringBuilder()
                for (child in tc.childElements()) {
                    if (child.localNameSafe() == "p") {
                        val (pHtml, imgs) = renderDocxParagraph(child, rels, styles, numberingOrdered, zip, imageCache)
                        imageCount += imgs
                        cellHtml.append(pHtml)
                    }
                }
                rowCells.add(RawCell(cellHtml.toString(), gridSpan, vMerge, bgHex))
            }
            grid.add(rowCells)
        }

        // Resolve vertical merges (vMerge) into HTML rowspan
        for (r in grid.indices) {
            var colCursor = 0
            for (cell in grid[r]) {
                if (cell.vMerge == "continue" && r > 0) {
                    // Find matching column in nearest non-skipped row above
                    for (up in r - 1 downTo 0) {
                        var upCol = 0
                        var matched = false
                        for (upCell in grid[up]) {
                            if (upCol == colCursor && !upCell.skip) {
                                upCell.rowSpan++
                                cell.skip = true
                                matched = true
                                break
                            }
                            upCol += upCell.colSpan
                        }
                        if (matched) break
                    }
                }
                colCursor += cell.colSpan
            }
        }

        val sb = StringBuilder()
        sb.append("<div class=\"table-wrap\"><table class=\"doc-table\">")
        for (row in grid) {
            sb.append("<tr>")
            for (cell in row) {
                if (cell.skip) continue
                sb.append("<td")
                if (cell.colSpan > 1) sb.append(" colspan=\"${cell.colSpan}\"")
                if (cell.rowSpan > 1) sb.append(" rowspan=\"${cell.rowSpan}\"")
                if (cell.bgHex != null && cell.bgHex != "FFFFFF") {
                    sb.append(" style=\"background-color:#${cell.bgHex};color:#1A1C1E;\"")
                }
                sb.append(">").append(cell.html).append("</td>")
            }
            sb.append("</tr>")
        }
        sb.append("</table></div>\n")
        return sb.toString() to imageCount
    }

    // -------------------------------------------------------------------------
    // EXCEL (.xlsx) & CSV / TSV
    // -------------------------------------------------------------------------

    private data class XlsxCellStyle(
        val bgHex: String? = null,
        val fgHex: String? = null,
        val bold: Boolean = false,
        val align: String = "left",
        val numFmtId: Int = 0,
    )

    private fun parseXlsx(file: File): OfficeDocument.Spreadsheet {
        ZipFile(file).use { zip ->
            val sharedStrings = readXlsxSharedStrings(zip)
            val cellStyles = readXlsxStyles(zip)
            val wbRels = readRelationships(zip, "xl/_rels/workbook.xml.rels", "xl/")

            val wbEntry = zip.getEntry("xl/workbook.xml")
                ?: throw IllegalStateException("无效的 Excel 文件（缺少 workbook.xml）")
            val wbDoc = parseXml(zip.getInputStream(wbEntry))
            val sheetsNode = wbDoc.documentElement.firstChildByLocalName("sheets")
            val sheetElements = sheetsNode?.childElements()?.filter { it.localNameSafe() == "sheet" }.orEmpty()

            val sheets = mutableListOf<ExcelSheet>()
            for ((idx, sheetEl) in sheetElements.withIndex()) {
                val name = sheetEl.attrLocal("name").orEmpty().ifBlank { "Sheet${idx + 1}" }
                val rId = sheetEl.attrLocal("id")
                val targetPath = rId?.let { wbRels[it] } ?: "xl/worksheets/sheet${idx + 1}.xml"
                val entry = zip.getEntry(targetPath) ?: zip.getEntry(targetPath.removePrefix("/")) ?: continue
                sheets.add(parseXlsxSheet(name, zip.getInputStream(entry), sharedStrings, cellStyles))
            }

            if (sheets.isEmpty()) {
                throw IllegalStateException("Excel 文件中未找到可读取的工作表")
            }
            return OfficeDocument.Spreadsheet(sheets = sheets, isCsv = false)
        }
    }

    private fun readXlsxSharedStrings(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        val doc = runCatching { parseXml(zip.getInputStream(entry)) }.getOrNull() ?: return emptyList()
        val list = ArrayList<String>()
        for (si in doc.documentElement.childElements().filter { it.localNameSafe() == "si" }) {
            val directT = si.firstChildByLocalName("t")
            if (directT != null) {
                list.add(directT.textContent.orEmpty())
            } else {
                val sb = StringBuilder()
                for (r in si.childElements().filter { it.localNameSafe() == "r" }) {
                    sb.append(r.firstChildByLocalName("t")?.textContent.orEmpty())
                }
                list.add(sb.toString())
            }
        }
        return list
    }

    private fun readXlsxStyles(zip: ZipFile): List<XlsxCellStyle> {
        val entry = zip.getEntry("xl/styles.xml") ?: return emptyList()
        val doc = runCatching { parseXml(zip.getInputStream(entry)) }.getOrNull() ?: return emptyList()
        val root = doc.documentElement

        // Fonts
        val fonts = root.firstChildByLocalName("fonts")?.childElements()
            ?.filter { it.localNameSafe() == "font" }
            ?.map { fontEl ->
                val bold = fontEl.firstChildByLocalName("b") != null
                val rgb = fontEl.firstChildByLocalName("color")?.attrLocal("rgb")
                bold to normalizeArgbToRgb(rgb)
            }.orEmpty()

        // Fills
        val fills = root.firstChildByLocalName("fills")?.childElements()
            ?.filter { it.localNameSafe() == "fill" }
            ?.map { fillEl ->
                val pattern = fillEl.firstChildByLocalName("patternFill")
                val pType = pattern?.attrLocal("patternType")
                if (pType == "solid") {
                    normalizeArgbToRgb(pattern.firstChildByLocalName("fgColor")?.attrLocal("rgb"))
                } else null
            }.orEmpty()

        // cellXfs
        return root.firstChildByLocalName("cellXfs")?.childElements()
            ?.filter { it.localNameSafe() == "xf" }
            ?.map { xf ->
                val fontId = xf.attrLocal("fontId")?.toIntOrNull() ?: -1
                val fillId = xf.attrLocal("fillId")?.toIntOrNull() ?: -1
                val numFmtId = xf.attrLocal("numFmtId")?.toIntOrNull() ?: 0
                val alignEl = xf.firstChildByLocalName("alignment")
                val align = when (alignEl?.attrLocal("horizontal")) {
                    "center", "centerContinuous" -> "center"
                    "right" -> "right"
                    else -> "left"
                }
                val (bold, fgHex) = fonts.getOrNull(fontId) ?: (false to null)
                val bgHex = fills.getOrNull(fillId)?.takeIf { it != "FFFFFF" && it != "000000" }
                XlsxCellStyle(
                    bgHex = bgHex,
                    fgHex = fgHex?.takeIf { it != "000000" },
                    bold = bold,
                    align = align,
                    numFmtId = numFmtId,
                )
            }.orEmpty()
    }

    private fun parseXlsxSheet(
        name: String,
        input: InputStream,
        sharedStrings: List<String>,
        cellStyles: List<XlsxCellStyle>,
    ): ExcelSheet {
        val doc = parseXml(input)
        val root = doc.documentElement
        val sheetData = root.firstChildByLocalName("sheetData")

        // Parse merged regions first: (r1, c1, r2, c2) 0-based
        data class MergeRect(val r1: Int, val c1: Int, val r2: Int, val c2: Int)
        val merges = root.firstChildByLocalName("mergeCells")?.childElements()
            ?.filter { it.localNameSafe() == "mergeCell" }
            ?.mapNotNull { mc ->
                val ref = mc.attrLocal("ref") ?: return@mapNotNull null
                val parts = ref.split(':')
                if (parts.size != 2) return@mapNotNull null
                val start = parseCellRef(parts[0]) ?: return@mapNotNull null
                val end = parseCellRef(parts[1]) ?: return@mapNotNull null
                MergeRect(start.first, start.second, end.first, end.second)
            }.orEmpty()

        val rowMap = LinkedHashMap<Int, MutableMap<Int, ExcelCell>>()
        var maxRow = 0
        var maxCol = 0
        var totalRows = 0
        var truncated = false

        val rowElements = sheetData?.childElements()?.filter { it.localNameSafe() == "row" }.orEmpty()
        totalRows = rowElements.size

        for (rowEl in rowElements) {
            val rowIdx = (rowEl.attrLocal("r")?.toIntOrNull() ?: (rowMap.size + 1)) - 1
            if (rowIdx < 0) continue
            if (rowIdx >= MAX_EXCEL_ROWS) {
                truncated = true
                continue
            }
            val cols = rowMap.getOrPut(rowIdx) { HashMap() }
            var fallbackCol = 0
            for (cEl in rowEl.childElements().filter { it.localNameSafe() == "c" }) {
                val ref = cEl.attrLocal("r")
                val colIdx = ref?.let { parseCellRef(it)?.second } ?: fallbackCol
                fallbackCol = colIdx + 1
                if (colIdx >= MAX_EXCEL_COLS) {
                    truncated = true
                    continue
                }
                val styleIdx = cEl.attrLocal("s")?.toIntOrNull() ?: -1
                val style = cellStyles.getOrNull(styleIdx)
                val type = cEl.attrLocal("t").orEmpty()
                val rawValue = cEl.firstChildByLocalName("v")?.textContent.orEmpty()
                val text = when (type) {
                    "s" -> rawValue.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                    "inlineStr" -> {
                        val isEl = cEl.firstChildByLocalName("is")
                        isEl?.firstChildByLocalName("t")?.textContent
                            ?: isEl?.childElements()?.filter { it.localNameSafe() == "r" }
                                ?.joinToString("") { it.firstChildByLocalName("t")?.textContent.orEmpty() }
                                .orEmpty()
                    }
                    "b" -> if (rawValue == "1") "TRUE" else "FALSE"
                    "str", "e" -> rawValue
                    else -> formatExcelNumber(rawValue, style?.numFmtId ?: 0)
                }
                if (text.isNotEmpty() || style?.bgHex != null) {
                    cols[colIdx] = ExcelCell(
                        text = text,
                        bgHex = style?.bgHex,
                        fgHex = style?.fgHex,
                        bold = style?.bold ?: false,
                        align = if (type.isEmpty() && rawValue.toDoubleOrNull() != null && style?.align == "left") "right" else (style?.align ?: "left"),
                    )
                    if (rowIdx + 1 > maxRow) maxRow = rowIdx + 1
                    if (colIdx + 1 > maxCol) maxCol = colIdx + 1
                }
            }
        }

        // Include merge bounds in grid dimensions
        for (m in merges) {
            if (m.r2 < MAX_EXCEL_ROWS && m.r2 + 1 > maxRow) maxRow = m.r2 + 1
            if (m.c2 < MAX_EXCEL_COLS && m.c2 + 1 > maxCol) maxCol = m.c2 + 1
        }

        val finalRows = maxRow.coerceIn(0, MAX_EXCEL_ROWS)
        val finalCols = maxCol.coerceIn(0, MAX_EXCEL_COLS)
        val grid = Array(finalRows) { r ->
            val src = rowMap[r]
            Array(finalCols) { c ->
                src?.get(c) ?: ExcelCell("")
            }
        }

        // Apply merged cells
        for (m in merges) {
            if (m.r1 >= finalRows || m.c1 >= finalCols) continue
            val r2 = m.r2.coerceAtMost(finalRows - 1)
            val c2 = m.c2.coerceAtMost(finalCols - 1)
            grid[m.r1][m.c1] = grid[m.r1][m.c1].copy(
                rowSpan = (r2 - m.r1 + 1).coerceAtLeast(1),
                colSpan = (c2 - m.c1 + 1).coerceAtLeast(1),
            )
            for (r in m.r1..r2) {
                for (c in m.c1..c2) {
                    if (r == m.r1 && c == m.c1) continue
                    grid[r][c] = grid[r][c].copy(hiddenByMerge = true)
                }
            }
        }

        return ExcelSheet(
            name = name,
            rows = grid.map { it.toList() },
            totalRows = totalRows.coerceAtLeast(finalRows),
            totalCols = finalCols,
            truncated = truncated,
        )
    }

    private fun parseDelimited(file: File, delimiter: Char): OfficeDocument.Spreadsheet {
        val bytes = file.readBytes()
        val text = decodeTextSmart(bytes)
        val parsedRows = mutableListOf<List<ExcelCell>>()
        var maxCols = 0
        var totalRows = 0
        var truncated = false

        val lines = parseCsvRecords(text, delimiter)
        totalRows = lines.size
        for ((idx, fields) in lines.withIndex()) {
            if (idx >= MAX_EXCEL_ROWS) {
                truncated = true
                break
            }
            val capped = if (fields.size > MAX_EXCEL_COLS) {
                truncated = true
                fields.take(MAX_EXCEL_COLS)
            } else fields
            if (capped.size > maxCols) maxCols = capped.size
            parsedRows.add(capped.mapIndexed { _, value ->
                ExcelCell(
                    text = value,
                    bold = idx == 0,
                    align = if (idx > 0 && value.toDoubleOrNull() != null) "right" else "left",
                )
            })
        }

        val normalized = parsedRows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { ExcelCell("") } else row
        }

        return OfficeDocument.Spreadsheet(
            sheets = listOf(
                ExcelSheet(
                    name = if (delimiter == '\t') "TSV 表格" else "CSV 表格",
                    rows = normalized,
                    totalRows = totalRows,
                    totalCols = maxCols,
                    truncated = truncated,
                ),
            ),
            isCsv = true,
        )
    }

    private fun parseCsvRecords(content: String, delimiter: Char): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val clean = content.removePrefix("\uFEFF")
        while (i < clean.length) {
            val ch = clean[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < clean.length && clean[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < clean.length && clean[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.setLength(0)
                        result.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        result.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            result.add(currentRow.toList())
        }
        return result
    }

    // -------------------------------------------------------------------------
    // POWERPOINT (.pptx)
    // -------------------------------------------------------------------------

    private fun parsePptx(file: File): OfficeDocument.Presentation {
        ZipFile(file).use { zip ->
            val presEntry = zip.getEntry("ppt/presentation.xml")
                ?: throw IllegalStateException("无效的 PPT 文件（缺少 presentation.xml）")
            val presDoc = parseXml(zip.getInputStream(presEntry))
            val presRoot = presDoc.documentElement

            val sldSz = presRoot.firstChildByLocalName("sldSz")
            val slideWidthEmu = sldSz?.attrLocal("cx")?.toLongOrNull()?.coerceAtLeast(1L) ?: 12192000L // 16:9 default
            val slideHeightEmu = sldSz?.attrLocal("cy")?.toLongOrNull()?.coerceAtLeast(1L) ?: 6858000L
            val aspectRatio = (slideWidthEmu.toFloat() / slideHeightEmu.toFloat()).coerceIn(1.1f, 2.2f)

            val presRels = readRelationships(zip, "ppt/_rels/presentation.xml.rels", "ppt/")
            val slideIds = presRoot.firstChildByLocalName("sldIdLst")?.childElements()
                ?.filter { it.localNameSafe() == "sldId" }
                ?.mapNotNull { it.attrLocal("id")?.let { rId -> presRels[rId] } }
                .orEmpty()

            val orderedSlidePaths = if (slideIds.isNotEmpty()) {
                slideIds
            } else {
                zip.entries().asSequence()
                    .map { it.name }
                    .filter { it.matches(Regex("^ppt/slides/slide\\d+\\.xml$")) }
                    .sortedBy { it.substringAfter("slide").substringBefore(".xml").toIntOrNull() ?: 0 }
                    .toList()
            }

            val imageCache = HashMap<String, String>()
            val slides = orderedSlidePaths.mapIndexedNotNull { idx, slidePath ->
                val entry = zip.getEntry(slidePath) ?: return@mapIndexedNotNull null
                val slideFileName = slidePath.substringAfterLast('/')
                val slideRels = readRelationships(zip, "ppt/slides/_rels/$slideFileName.rels", "ppt/slides/")
                parsePptSlide(
                    index = idx + 1,
                    input = zip.getInputStream(entry),
                    rels = slideRels,
                    zip = zip,
                    slideW = slideWidthEmu.toFloat(),
                    slideH = slideHeightEmu.toFloat(),
                    imageCache = imageCache,
                )
            }

            if (slides.isEmpty()) {
                throw IllegalStateException("PPT 文件中未找到可预览的幻灯片")
            }
            return OfficeDocument.Presentation(slides = slides, aspectRatio = aspectRatio)
        }
    }

    private fun parsePptSlide(
        index: Int,
        input: InputStream,
        rels: Map<String, String>,
        zip: ZipFile,
        slideW: Float,
        slideH: Float,
        imageCache: MutableMap<String, String>,
    ): PptSlide {
        val doc = parseXml(input)
        val cSld = doc.documentElement.firstChildByLocalName("cSld")

        // Background color or image
        val bgPr = cSld?.firstChildByLocalName("bg")?.firstChildByLocalName("bgPr")
        val bgHex = extractDrawingColor(bgPr)
        val bgBlipId = bgPr?.findDescendantByLocalName("blip")?.attrLocal("embed")
        val bgImageUri = bgBlipId?.let { rels[it] }?.let { loadZipImageDataUri(zip, it, imageCache) }

        val elements = mutableListOf<PptElement>()
        val outline = mutableListOf<String>()

        val spTree = cSld?.firstChildByLocalName("spTree")
        if (spTree != null) {
            collectPptElements(spTree, rels, zip, slideW, slideH, imageCache, elements, outline)
        }

        return PptSlide(
            index = index,
            backgroundHex = bgHex,
            backgroundImageUri = bgImageUri,
            elements = elements,
            outlineLines = outline,
        )
    }

    private fun collectPptElements(
        container: Element,
        rels: Map<String, String>,
        zip: ZipFile,
        slideW: Float,
        slideH: Float,
        imageCache: MutableMap<String, String>,
        elements: MutableList<PptElement>,
        outline: MutableList<String>,
    ) {
        for (child in container.childElements()) {
            when (child.localNameSafe()) {
                "grpSp" -> collectPptElements(child, rels, zip, slideW, slideH, imageCache, elements, outline)
                "sp" -> {
                    val spPr = child.firstChildByLocalName("spPr")
                    val bounds = extractXfrmBounds(spPr, slideW, slideH)
                    val fillHex = extractDrawingColor(spPr)
                    val txBody = child.firstChildByLocalName("txBody")
                    val paragraphs = parsePptParagraphs(txBody)
                    val plainLines = paragraphs.map { p -> p.runs.joinToString("") { it.text }.trim() }.filter { it.isNotEmpty() }
                    outline.addAll(plainLines)
                    if (bounds != null && (paragraphs.isNotEmpty() || fillHex != null)) {
                        elements.add(
                            PptElement.TextBox(
                                leftPct = bounds[0],
                                topPct = bounds[1],
                                widthPct = bounds[2],
                                heightPct = bounds[3],
                                fillHex = fillHex,
                                paragraphs = paragraphs,
                            ),
                        )
                    }
                }
                "pic" -> {
                    val spPr = child.firstChildByLocalName("spPr")
                    val bounds = extractXfrmBounds(spPr, slideW, slideH) ?: continue
                    val embedId = child.findDescendantByLocalName("blip")?.attrLocal("embed") ?: continue
                    val path = rels[embedId] ?: continue
                    val dataUri = loadZipImageDataUri(zip, path, imageCache) ?: continue
                    elements.add(
                        PptElement.Picture(
                            leftPct = bounds[0],
                            topPct = bounds[1],
                            widthPct = bounds[2],
                            heightPct = bounds[3],
                            dataUri = dataUri,
                        ),
                    )
                }
                "graphicFrame" -> {
                    val xfrm = child.firstChildByLocalName("xfrm")
                    val bounds = extractXfrmBoundsFromXfrm(xfrm, slideW, slideH) ?: continue
                    val tbl = child.findDescendantByLocalName("tbl") ?: continue
                    val rows = tbl.childElements().filter { it.localNameSafe() == "tr" }.map { tr ->
                        tr.childElements().filter { it.localNameSafe() == "tc" }.map { tc ->
                            val paras = parsePptParagraphs(tc.firstChildByLocalName("txBody"))
                            paras.joinToString("\n") { p -> p.runs.joinToString("") { it.text } }.trim()
                        }
                    }
                    if (rows.isNotEmpty()) {
                        rows.forEach { r ->
                            val joined = r.filter { it.isNotBlank() }.joinToString(" | ")
                            if (joined.isNotBlank()) outline.add(joined)
                        }
                        elements.add(
                            PptElement.Table(
                                leftPct = bounds[0],
                                topPct = bounds[1],
                                widthPct = bounds[2],
                                heightPct = bounds[3],
                                rows = rows,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun parsePptParagraphs(txBody: Element?): List<PptParagraph> {
        if (txBody == null) return emptyList()
        val list = mutableListOf<PptParagraph>()
        for (p in txBody.childElements().filter { it.localNameSafe() == "p" }) {
            val pPr = p.firstChildByLocalName("pPr")
            val align = when (pPr?.attrLocal("algn")) {
                "ctr" -> "center"
                "r" -> "right"
                "just" -> "justify"
                else -> "left"
            }
            val bullet = pPr?.firstChildByLocalName("buChar") != null || pPr?.firstChildByLocalName("buAutoNum") != null
            val runs = mutableListOf<PptTextRun>()
            for (child in p.childElements()) {
                when (child.localNameSafe()) {
                    "r" -> {
                        val t = child.firstChildByLocalName("t")?.textContent.orEmpty()
                        if (t.isNotEmpty()) {
                            val rPr = child.firstChildByLocalName("rPr")
                            val bold = rPr?.attrLocal("b") == "1"
                            val italic = rPr?.attrLocal("i") == "1"
                            val szPt = rPr?.attrLocal("sz")?.toFloatOrNull()?.let { it / 100f }
                            val colorHex = extractDrawingColor(rPr)
                            runs.add(PptTextRun(t, bold, italic, colorHex, szPt))
                        }
                    }
                    "br" -> runs.add(PptTextRun("\n"))
                }
            }
            if (runs.isNotEmpty()) {
                list.add(PptParagraph(runs = runs, align = align, bullet = bullet))
            }
        }
        return list
    }

    private fun extractXfrmBounds(spPr: Element?, slideW: Float, slideH: Float): FloatArray? {
        return extractXfrmBoundsFromXfrm(spPr?.firstChildByLocalName("xfrm"), slideW, slideH)
    }

    private fun extractXfrmBoundsFromXfrm(xfrm: Element?, slideW: Float, slideH: Float): FloatArray? {
        if (xfrm == null) return null
        val off = xfrm.firstChildByLocalName("off") ?: return null
        val ext = xfrm.firstChildByLocalName("ext") ?: return null
        val x = off.attrLocal("x")?.toFloatOrNull() ?: return null
        val y = off.attrLocal("y")?.toFloatOrNull() ?: return null
        val cx = ext.attrLocal("cx")?.toFloatOrNull() ?: return null
        val cy = ext.attrLocal("cy")?.toFloatOrNull() ?: return null
        if (cx <= 0f || cy <= 0f) return null
        return floatArrayOf(
            (x / slideW * 100f).coerceIn(-10f, 100f),
            (y / slideH * 100f).coerceIn(-10f, 100f),
            (cx / slideW * 100f).coerceIn(1f, 110f),
            (cy / slideH * 100f).coerceIn(1f, 110f),
        )
    }

    private fun extractDrawingColor(parent: Element?): String? {
        if (parent == null) return null
        val solid = parent.firstChildByLocalName("solidFill")
        val srgb = solid?.firstChildByLocalName("srgbClr")?.attrLocal("val")
        if (srgb != null) return normalizeHexColor(srgb)
        val gradStop = parent.firstChildByLocalName("gradFill")?.findDescendantByLocalName("srgbClr")?.attrLocal("val")
        return normalizeHexColor(gradStop)
    }

    // -------------------------------------------------------------------------
    // SHARED HELPERS
    // -------------------------------------------------------------------------

    private fun readRelationships(zip: ZipFile, relsPath: String, baseDir: String): Map<String, String> {
        val entry = zip.getEntry(relsPath) ?: return emptyMap()
        val doc = runCatching { parseXml(zip.getInputStream(entry)) }.getOrNull() ?: return emptyMap()
        val map = HashMap<String, String>()
        for (rel in doc.documentElement.childElements().filter { it.localNameSafe() == "Relationship" }) {
            val id = rel.attrLocal("Id") ?: continue
            val target = rel.attrLocal("Target") ?: continue
            val mode = rel.attrLocal("TargetMode")
            if (mode.equals("External", ignoreCase = true)) {
                map[id] = target
            } else {
                map[id] = resolveZipPath(baseDir, target)
            }
        }
        return map
    }

    private fun resolveZipPath(baseDir: String, target: String): String {
        if (target.startsWith("/")) return target.removePrefix("/")
        val parts = (baseDir + target).split('/').filter { it.isNotEmpty() && it != "." }
        val stack = ArrayDeque<String>()
        for (p in parts) {
            if (p == "..") {
                if (stack.isNotEmpty()) stack.removeLast()
            } else {
                stack.addLast(p)
            }
        }
        return stack.joinToString("/")
    }

    private fun loadZipImageDataUri(
        zip: ZipFile,
        path: String,
        cache: MutableMap<String, String>,
    ): String? {
        cache[path]?.let { return it }
        val entry = zip.getEntry(path) ?: return null
        if (entry.size > MAX_EMBEDDED_IMAGE_BYTES) return null
        val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mime = when (ext) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "svg" -> "image/svg+xml"
            else -> return null
        }
        val bytes = zip.getInputStream(entry).use { it.readBytes() }
        if (bytes.size > MAX_EMBEDDED_IMAGE_BYTES) return null
        val encoded = Base64.getEncoder().encodeToString(bytes)
        val uri = "data:$mime;base64,$encoded"
        cache[path] = uri
        return uri
    }

    private fun parseXml(input: InputStream): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        return input.use { factory.newDocumentBuilder().parse(it) }
    }

    private fun parseCellRef(ref: String): Pair<Int, Int>? {
        var col = 0
        var i = 0
        while (i < ref.length && ref[i].isLetter()) {
            col = col * 26 + (ref[i].uppercaseChar() - 'A' + 1)
            i++
        }
        val row = ref.substring(i).toIntOrNull() ?: return null
        if (col <= 0 || row <= 0) return null
        return (row - 1) to (col - 1)
    }

    private val numberFormat = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat = DecimalFormat("#.######")
    }

    private val excelDateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    private fun formatExcelNumber(raw: String, numFmtId: Int): String {
        if (raw.isEmpty()) return ""
        val num = raw.toDoubleOrNull() ?: return raw
        // Standard built-in Excel date format IDs
        if (numFmtId in 14..22 || numFmtId in 45..47) {
            if (num in 1.0..100000.0) {
                val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(1899, Calendar.DECEMBER, 30)
                    add(Calendar.DAY_OF_YEAR, num.toInt())
                }
                return excelDateFormat.get()!!.format(cal.time)
            }
        }
        if (numFmtId == 9 || numFmtId == 10) {
            return String.format(Locale.US, "%.1f%%", num * 100.0)
        }
        return numberFormat.get()!!.format(num)
    }

    private fun decodeTextSmart(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        if (!utf8.contains('\uFFFD')) return utf8
        return runCatching { String(bytes, Charset.forName("GBK")) }.getOrDefault(utf8)
    }

    private fun mapWordAlign(jc: String?): String? = when (jc) {
        "center" -> "center"
        "right", "end" -> "right"
        "both", "distribute" -> "justify"
        "left", "start" -> "left"
        else -> null
    }

    private fun normalizeHexColor(raw: String?): String? {
        if (raw.isNullOrBlank() || raw.equals("auto", ignoreCase = true)) return null
        val clean = raw.removePrefix("#").uppercase(Locale.ROOT)
        return if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'A'..'F' }) clean else null
    }

    private fun normalizeArgbToRgb(argb: String?): String? {
        if (argb.isNullOrBlank()) return null
        val clean = argb.removePrefix("#").uppercase(Locale.ROOT)
        val rgb = when (clean.length) {
            8 -> clean.substring(2)
            6 -> clean
            else -> return null
        }
        return if (rgb.all { it in '0'..'9' || it in 'A'..'F' }) rgb else null
    }

    internal fun escapeHtml(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun Element.localNameSafe(): String = localName ?: tagName.substringAfter(':')

    private fun Element.childElements(): List<Element> {
        val list = mutableListOf<Element>()
        var node: Node? = firstChild
        while (node != null) {
            if (node is Element) list.add(node)
            node = node.nextSibling
        }
        return list
    }

    private fun Element.firstChildByLocalName(name: String): Element? {
        var node: Node? = firstChild
        while (node != null) {
            if (node is Element && node.localNameSafe() == name) return node
            node = node.nextSibling
        }
        return null
    }

    private fun Element.findDescendantByLocalName(name: String): Element? {
        val queue = ArrayDeque<Element>()
        queue.add(this)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            var node: Node? = cur.firstChild
            while (node != null) {
                if (node is Element) {
                    if (node.localNameSafe() == name) return node
                    queue.addLast(node)
                }
                node = node.nextSibling
            }
        }
        return null
    }

    private fun Element.attrLocal(local: String): String? {
        val attrs = attributes ?: return null
        for (i in 0 until attrs.length) {
            val a = attrs.item(i)
            val n = a.localName ?: a.nodeName.substringAfter(':')
            if (n == local) return a.nodeValue
        }
        return null
    }
}
