package com.smbbrowser.plugin.office

import java.util.Locale

/**
 * Renders parsed OfficeDocument models into crisp, responsive, dark/light-aware HTML
 * for Android's built-in WebView (pinch-to-zoom, free text selection, zero external network access).
 */
object OfficeHtmlRenderer {

    fun renderWordHtml(
        word: OfficeDocument.Word,
        darkTheme: Boolean,
        fontScalePct: Int = 100,
    ): String {
        val bg = if (darkTheme) "#121318" else "#FAFBFF"
        val cardBg = if (darkTheme) "#1B1D24" else "#FFFFFF"
        val fg = if (darkTheme) "#E5E7EB" else "#1C1E26"
        val muted = if (darkTheme) "#9CA3AF" else "#6B7280"
        val border = if (darkTheme) "#2E3240" else "#E2E6F0"
        val link = if (darkTheme) "#7CB3FF" else "#1A56DB"
        val tableHeaderBg = if (darkTheme) "#232632" else "#F2F5FC"

        return """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1.0, minimum-scale=0.5, maximum-scale=5.0, user-scalable=yes"/>
<style>
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0;
    background: $bg;
    color: $fg;
    font-family: -apple-system, "Noto Sans CJK SC", "PingFang SC", Roboto, sans-serif;
    font-size: ${15 * fontScalePct / 100}px;
    line-height: 1.72;
    word-break: break-word;
    -webkit-text-size-adjust: 100%;
  }
  .page {
    max-width: 820px;
    margin: 12px auto 32px auto;
    padding: 20px 18px 28px 18px;
    background: $cardBg;
    border-radius: 16px;
    box-shadow: 0 2px 12px rgba(0,0,0,${if (darkTheme) "0.28" else "0.05"});
  }
  h1 { font-size: 1.55em; line-height: 1.35; margin: 0.7em 0 0.45em; font-weight: 700; }
  h2 { font-size: 1.32em; line-height: 1.4; margin: 0.75em 0 0.4em; font-weight: 700; }
  h3 { font-size: 1.15em; line-height: 1.45; margin: 0.65em 0 0.35em; font-weight: 600; }
  h4 { font-size: 1.05em; line-height: 1.45; margin: 0.55em 0 0.3em; font-weight: 600; }
  p { margin: 0.42em 0; }
  p.empty-p { margin: 0.25em 0; line-height: 0.6; }
  a { color: $link; text-decoration: none; border-bottom: 1px solid ${link}55; }
  .list-mark { color: $muted; font-weight: 600; }
  .doc-img {
    display: block;
    max-width: 100%;
    height: auto;
    margin: 10px auto;
    border-radius: 8px;
  }
  .table-wrap {
    width: 100%;
    overflow-x: auto;
    margin: 12px 0;
    border-radius: 10px;
    border: 1px solid $border;
  }
  table.doc-table {
    width: 100%;
    border-collapse: collapse;
    font-size: 0.92em;
    min-width: 280px;
  }
  table.doc-table td {
    border: 1px solid $border;
    padding: 7px 10px;
    vertical-align: top;
  }
  table.doc-table tr:first-child td {
    background: $tableHeaderBg;
    font-weight: 600;
  }
  table.doc-table td p { margin: 0.15em 0; }
</style>
</head>
<body>
  <article class="page">
    ${word.htmlBody.ifBlank { "<p style=\"color:$muted;text-align:center;padding:32px 0;\">文档正文为空</p>" }}
  </article>
</body>
</html>
        """.trimIndent()
    }

    fun renderSheetHtml(
        sheet: ExcelSheet,
        darkTheme: Boolean,
        searchQuery: String = "",
    ): String {
        val bg = if (darkTheme) "#121318" else "#FFFFFF"
        val fg = if (darkTheme) "#E5E7EB" else "#1A1C24"
        val headerBg = if (darkTheme) "#1F2330" else "#F2F5FB"
        val headerFg = if (darkTheme) "#9CA8C2" else "#5B6478"
        val border = if (darkTheme) "#2D3140" else "#DFE4EF"
        val highlight = if (darkTheme) "#4D3D12" else "#FFF3BF"
        val queryLower = searchQuery.trim().lowercase(Locale.ROOT)

        val sb = StringBuilder(16384)
        sb.append(
            """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1.0, minimum-scale=0.5, maximum-scale=5.0, user-scalable=yes"/>
<style>
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0;
    background: $bg; color: $fg;
    font-family: -apple-system, "Noto Sans CJK SC", Roboto, sans-serif;
    font-size: 13px;
  }
  table {
    border-collapse: separate;
    border-spacing: 0;
    min-width: 100%;
  }
  th, td {
    border-right: 1px solid $border;
    border-bottom: 1px solid $border;
    padding: 7px 10px;
    max-width: 260px;
    min-width: 64px;
    white-space: pre-wrap;
    word-break: break-word;
    vertical-align: middle;
  }
  thead th {
    position: sticky; top: 0; z-index: 3;
    background: $headerBg; color: $headerFg;
    font-weight: 600; text-align: center;
    font-size: 11px; padding: 5px 8px;
  }
  th.row-num {
    position: sticky; left: 0; z-index: 2;
    background: $headerBg; color: $headerFg;
    min-width: 36px; max-width: 48px;
    text-align: center; font-size: 11px; font-weight: 500;
  }
  thead th.corner { left: 0; z-index: 4; }
  tr.first-data-row td {
    font-weight: 600;
    background: ${if (darkTheme) "#1A1E2B" else "#F8FAFF"};
  }
  td.match { background: $highlight !important; }
  td:active { outline: 2px solid #3B82F6; outline-offset: -2px; }
</style>
<script>
  function selectCell(ref, el) {
    if (window.QingzhouOffice && window.QingzhouOffice.onCellSelected) {
      window.QingzhouOffice.onCellSelected(ref, el.innerText || "");
    }
  }
</script>
</head>
<body>
            """.trimIndent(),
        )

        if (sheet.rows.isEmpty() || sheet.totalCols == 0) {
            sb.append("<div style=\"padding:48px 16px;text-align:center;color:$headerFg;\">当前工作表为空</div>")
        } else {
            sb.append("<table><thead><tr><th class=\"corner row-num\">#</th>")
            for (c in 0 until sheet.totalCols) {
                sb.append("<th>").append(columnLetter(c)).append("</th>")
            }
            sb.append("</tr></thead><tbody>")
            for ((rIdx, row) in sheet.rows.withIndex()) {
                sb.append(if (rIdx == 0) "<tr class=\"first-data-row\">" else "<tr>")
                sb.append("<th class=\"row-num\">").append(rIdx + 1).append("</th>")
                for ((cIdx, cell) in row.withIndex()) {
                    if (cell.hiddenByMerge) continue
                    val ref = "${columnLetter(cIdx)}${rIdx + 1}"
                    val isMatch = queryLower.isNotEmpty() && cell.text.lowercase(Locale.ROOT).contains(queryLower)
                    sb.append("<td")
                    if (isMatch) sb.append(" class=\"match\"")
                    if (cell.colSpan > 1) sb.append(" colspan=\"${cell.colSpan}\"")
                    if (cell.rowSpan > 1) sb.append(" rowspan=\"${cell.rowSpan}\"")
                    val style = StringBuilder()
                    if (cell.align != "left") style.append("text-align:${cell.align};")
                    if (cell.bold) style.append("font-weight:600;")
                    if (cell.bgHex != null) {
                        style.append("background-color:#${cell.bgHex};")
                        if (cell.fgHex == null) style.append("color:#1A1C24;")
                    }
                    if (cell.fgHex != null) style.append("color:#${cell.fgHex};")
                    if (style.isNotEmpty()) sb.append(" style=\"$style\"")
                    sb.append(" onclick=\"selectCell('$ref', this)\">")
                    sb.append(OfficeDocumentParser.escapeHtml(cell.text))
                    sb.append("</td>")
                }
                sb.append("</tr>")
            }
            sb.append("</tbody></table>")
        }

        sb.append("</body></html>")
        return sb.toString()
    }

    fun renderPptSlideHtml(
        slide: PptSlide,
        aspectRatio: Float,
        darkTheme: Boolean,
    ): String {
        val outerBg = if (darkTheme) "#101217" else "#EEF1F8"
        val slideBg = slide.backgroundHex?.let { "#$it" } ?: "#FFFFFF"
        val canvasWidthPx = 960
        val canvasHeightPx = (canvasWidthPx / aspectRatio).toInt().coerceIn(480, 900)

        val sb = StringBuilder(8192)
        sb.append(
            """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1.0, minimum-scale=0.5, maximum-scale=5.0, user-scalable=yes"/>
<style>
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0;
    width: 100%; height: 100%;
    background: $outerBg;
    display: flex; align-items: center; justify-content: center;
    font-family: -apple-system, "Noto Sans CJK SC", Roboto, sans-serif;
  }
  .stage {
    width: 100%;
    padding: 12px;
    display: flex; justify-content: center; align-items: center;
  }
  .slide {
    position: relative;
    width: 100%;
    aspect-ratio: ${"%.4f".format(Locale.US, aspectRatio)};
    max-width: ${canvasWidthPx}px;
    background: $slideBg;
    ${if (slide.backgroundImageUri != null) "background-image:url('${slide.backgroundImageUri}');background-size:cover;background-position:center;" else ""}
    border-radius: 12px;
    overflow: hidden;
    box-shadow: 0 8px 28px rgba(0,0,0,${if (darkTheme) "0.45" else "0.14"});
    color: #1A1C24;
  }
  .el {
    position: absolute;
    overflow: hidden;
  }
  .txt {
    padding: 2px 4px;
    line-height: 1.28;
    word-break: break-word;
  }
  .txt p { margin: 0 0 3px 0; }
  .pic {
    width: 100%; height: 100%;
    object-fit: contain;
    display: block;
  }
  table.ppt-tbl {
    width: 100%; height: 100%;
    border-collapse: collapse;
    font-size: 10px;
    background: rgba(255,255,255,0.92);
  }
  table.ppt-tbl td {
    border: 1px solid #CBD5E1;
    padding: 3px 5px;
    vertical-align: middle;
  }
</style>
</head>
<body>
<div class="stage">
  <div class="slide" data-h="$canvasHeightPx">
            """.trimIndent(),
        )

        for (el in slide.elements) {
            val pos = String.format(
                Locale.US,
                "left:%.2f%%;top:%.2f%%;width:%.2f%%;height:%.2f%%;",
                el.leftPct,
                el.topPct,
                el.widthPct,
                el.heightPct,
            )
            when (el) {
                is PptElement.Picture -> {
                    sb.append("<div class=\"el\" style=\"$pos\"><img class=\"pic\" src=\"${el.dataUri}\"/></div>")
                }
                is PptElement.TextBox -> {
                    val fillCss = el.fillHex?.let { "background-color:#$it;border-radius:4px;" }.orEmpty()
                    sb.append("<div class=\"el txt\" style=\"$pos$fillCss\">")
                    for (p in el.paragraphs) {
                        sb.append("<p style=\"text-align:${p.align};\">")
                        if (p.bullet) sb.append("• ")
                        for (run in p.runs) {
                            if (run.text == "\n") {
                                sb.append("<br/>")
                                continue
                            }
                            val rCss = StringBuilder()
                            if (run.bold) rCss.append("font-weight:700;")
                            if (run.italic) rCss.append("font-style:italic;")
                            if (run.colorHex != null) rCss.append("color:#${run.colorHex};")
                            // Scale PPT point sizes proportionally to mobile screen width (~0.48x)
                            val scaledPx = ((run.fontSizePt ?: 16f) * 0.56f).coerceIn(8.5f, 26f)
                            rCss.append("font-size:${"%.1f".format(Locale.US, scaledPx)}px;")
                            sb.append("<span style=\"$rCss\">")
                                .append(OfficeDocumentParser.escapeHtml(run.text))
                                .append("</span>")
                        }
                        sb.append("</p>")
                    }
                    sb.append("</div>")
                }
                is PptElement.Table -> {
                    sb.append("<div class=\"el\" style=\"$pos\"><table class=\"ppt-tbl\">")
                    for (row in el.rows) {
                        sb.append("<tr>")
                        for (cell in row) {
                            sb.append("<td>").append(OfficeDocumentParser.escapeHtml(cell)).append("</td>")
                        }
                        sb.append("</tr>")
                    }
                    sb.append("</table></div>")
                }
            }
        }

        sb.append("</div></div></body></html>")
        return sb.toString()
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.toString()
    }
}
