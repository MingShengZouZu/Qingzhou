package com.smbbrowser.plugin.office

import com.smbbrowser.plugin.sdk.OfficePluginService
import com.smbbrowser.plugin.sdk.PluginExcelCell
import com.smbbrowser.plugin.sdk.PluginExcelSheet
import com.smbbrowser.plugin.sdk.PluginOfficeDocument
import com.smbbrowser.plugin.sdk.PluginPptElement
import com.smbbrowser.plugin.sdk.PluginPptParagraph
import com.smbbrowser.plugin.sdk.PluginPptSlide
import com.smbbrowser.plugin.sdk.PluginPptTextRun
import java.io.File

/**
 * Entry point instantiated dynamically via DexClassLoader by Qingzhou Core.
 */
@Suppress("unused")
class OfficePluginServiceImpl : OfficePluginService {

    override val pluginVersion: String = "2.0.0"

    override fun parse(file: File, fileName: String): PluginOfficeDocument {
        return when (val doc = OfficeDocumentParser.parse(file, fileName)) {
            is OfficeDocument.Word -> PluginOfficeDocument.Word(
                htmlBody = doc.htmlBody,
                paragraphCount = doc.paragraphCount,
                tableCount = doc.tableCount,
                imageCount = doc.imageCount,
            )
            is OfficeDocument.Spreadsheet -> PluginOfficeDocument.Spreadsheet(
                sheets = doc.sheets.map { s ->
                    PluginExcelSheet(
                        name = s.name,
                        rows = s.rows.map { r ->
                            r.map { c ->
                                PluginExcelCell(
                                    text = c.text,
                                    bgHex = c.bgHex,
                                    fgHex = c.fgHex,
                                    bold = c.bold,
                                    align = c.align,
                                    colSpan = c.colSpan,
                                    rowSpan = c.rowSpan,
                                    hiddenByMerge = c.hiddenByMerge,
                                )
                            }
                        },
                        totalRows = s.totalRows,
                        totalCols = s.totalCols,
                        truncated = s.truncated,
                    )
                },
                isCsv = doc.isCsv,
            )
            is OfficeDocument.Presentation -> PluginOfficeDocument.Presentation(
                slides = doc.slides.map { sl ->
                    PluginPptSlide(
                        index = sl.index,
                        backgroundHex = sl.backgroundHex,
                        backgroundImageUri = sl.backgroundImageUri,
                        elements = sl.elements.map { el ->
                            when (el) {
                                is PptElement.TextBox -> PluginPptElement.TextBox(
                                    leftPct = el.leftPct,
                                    topPct = el.topPct,
                                    widthPct = el.widthPct,
                                    heightPct = el.heightPct,
                                    fillHex = el.fillHex,
                                    paragraphs = el.paragraphs.map { p ->
                                        PluginPptParagraph(
                                            runs = p.runs.map { r ->
                                                PluginPptTextRun(r.text, r.bold, r.italic, r.colorHex, r.fontSizePt)
                                            },
                                            align = p.align,
                                            bullet = p.bullet,
                                        )
                                    },
                                )
                                is PptElement.Picture -> PluginPptElement.Picture(
                                    leftPct = el.leftPct,
                                    topPct = el.topPct,
                                    widthPct = el.widthPct,
                                    heightPct = el.heightPct,
                                    dataUri = el.dataUri,
                                )
                                is PptElement.Table -> PluginPptElement.Table(
                                    leftPct = el.leftPct,
                                    topPct = el.topPct,
                                    widthPct = el.widthPct,
                                    heightPct = el.heightPct,
                                    rows = el.rows,
                                )
                            }
                        },
                        outlineLines = sl.outlineLines,
                    )
                },
                aspectRatio = doc.aspectRatio,
            )
            is OfficeDocument.LegacyBinary -> PluginOfficeDocument.LegacyBinary(doc.extension)
        }
    }

    override fun renderWordHtml(word: PluginOfficeDocument.Word, darkTheme: Boolean, fontScalePct: Int): String {
        return OfficeHtmlRenderer.renderWordHtml(
            word = OfficeDocument.Word(word.htmlBody, word.paragraphCount, word.tableCount, word.imageCount),
            darkTheme = darkTheme,
            fontScalePct = fontScalePct,
        )
    }

    override fun renderSheetHtml(sheet: PluginExcelSheet, darkTheme: Boolean, searchQuery: String): String {
        val internal = ExcelSheet(
            name = sheet.name,
            rows = sheet.rows.map { r ->
                r.map { c ->
                    ExcelCell(c.text, c.bgHex, c.fgHex, c.bold, c.align, c.colSpan, c.rowSpan, c.hiddenByMerge)
                }
            },
            totalRows = sheet.totalRows,
            totalCols = sheet.totalCols,
            truncated = sheet.truncated,
        )
        return OfficeHtmlRenderer.renderSheetHtml(internal, darkTheme, searchQuery)
    }

    override fun renderPptSlideHtml(slide: PluginPptSlide, aspectRatio: Float, darkTheme: Boolean): String {
        val internal = PptSlide(
            index = slide.index,
            backgroundHex = slide.backgroundHex,
            backgroundImageUri = slide.backgroundImageUri,
            elements = slide.elements.map { el ->
                when (el) {
                    is PluginPptElement.TextBox -> PptElement.TextBox(
                        el.leftPct, el.topPct, el.widthPct, el.heightPct, el.fillHex,
                        el.paragraphs.map { p ->
                            PptParagraph(
                                p.runs.map { r -> PptTextRun(r.text, r.bold, r.italic, r.colorHex, r.fontSizePt) },
                                p.align, p.bullet,
                            )
                        },
                    )
                    is PluginPptElement.Picture -> PptElement.Picture(
                        el.leftPct, el.topPct, el.widthPct, el.heightPct, el.dataUri,
                    )
                    is PluginPptElement.Table -> PptElement.Table(
                        el.leftPct, el.topPct, el.widthPct, el.heightPct, el.rows,
                    )
                }
            },
            outlineLines = slide.outlineLines,
        )
        return OfficeHtmlRenderer.renderPptSlideHtml(internal, aspectRatio, darkTheme)
    }
}
