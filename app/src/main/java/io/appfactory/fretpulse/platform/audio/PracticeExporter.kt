package io.appfactory.fretpulse.platform.audio

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import io.appfactory.fretpulse.R
import io.appfactory.fretpulse.domain.dsp.ChordVoicingLibrary
import io.appfactory.fretpulse.domain.dsp.FocusIsolator
import io.appfactory.fretpulse.domain.dsp.StereoAudioData
import io.appfactory.fretpulse.domain.dsp.WaveformMath
import io.appfactory.fretpulse.domain.dsp.WsolaTimeStretcher
import io.appfactory.fretpulse.domain.export.ChordProFormatter
import io.appfactory.fretpulse.domain.model.FrettedVoicing
import io.appfactory.fretpulse.domain.model.SongPracticePreset
import io.appfactory.fretpulse.platform.AppLocaleManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Exports ChordPro (.cho) charts, printable A4 PDF practice sheets with chord diagrams,
 * and slowed/transposed/isolated A-B WAV practice clips offline.
 */
class PracticeExporter(private val context: Context) {
    private val exportDir: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    suspend fun exportChordPro(song: SongPracticePreset): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeSlug = slugify(song.title)
            val file = File(exportDir, "${safeSlug}_fretpulse.cho")
            file.writeText(ChordProFormatter.format(song))
            file
        }
    }

    suspend fun exportPdfSheet(song: SongPracticePreset): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeSlug = slugify(song.title)
            val outFile = File(exportDir, "${safeSlug}_sheet.pdf")
            val doc = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                val page = doc.startPage(pageInfo)
                drawPdfPracticePage(page.canvas, song)
                doc.finishPage(page)
                FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
            } finally {
                doc.close()
            }
            outFile
        }
    }

    suspend fun exportLoopClipWav(song: SongPracticePreset, sourceAudio: StereoAudioData): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(sourceAudio.frameCount >= 32) { "Audio clip is too short to export." }
                val sr = sourceAudio.sampleRate
                val startFrame =
                    ((song.loopStartMs / 1_000.0) * sr)
                        .roundToInt()
                        .coerceIn(0, sourceAudio.frameCount - 2)
                val endFrame =
                    ((song.loopEndMs / 1_000.0) * sr)
                        .roundToInt()
                        .coerceIn(startFrame + 1, sourceAudio.frameCount)
                val segment =
                    StereoAudioData(
                        sampleRate = sr,
                        left = sourceAudio.left.copyOfRange(startFrame, endFrame),
                        right = sourceAudio.right.copyOfRange(startFrame, endFrame),
                    )
                val focused = FocusIsolator.apply(segment, song.focusMode)
                val rendered =
                    WsolaTimeStretcher.processStereo(
                        audio = focused,
                        speedRatio = song.speedPercent / 100f,
                        transposeSemitones = song.transposeSemitones,
                    )
                val safeSlug = slugify(song.title)
                val file = File(exportDir, "${safeSlug}_${song.speedPercent}pct_loop.wav")
                WaveformMath.writeStereoWav(rendered, file)
                file
            }
        }

    fun shareFileIntent(file: File, mimeType: String, chooserTitle: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        return Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun drawPdfPracticePage(canvas: android.graphics.Canvas, song: SongPracticePreset) {
        val locCtx = AppLocaleManager.wrapContext(context)
        val bgPaint = Paint().apply { color = Color.parseColor("#F7F4EC") }
        canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#181715")
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
            }
        val metaPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#5A564E")
                textSize = 12f
                typeface = Typeface.MONOSPACE
            }
        val accentPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B45309")
                strokeWidth = 2f
            }

        canvas.drawText(song.title, 42f, 56f, titlePaint)
        val metaLine =
            locCtx.getString(
                R.string.pdf_meta_line_format,
                song.artist.ifBlank { locCtx.getString(R.string.pdf_sheet_subtitle) },
                song.bpm,
                song.timeSignature.label,
                song.keySignature,
                song.capoFret,
            )
        canvas.drawText(metaLine, 42f, 78f, metaPaint)
        val loopLine =
            locCtx.getString(
                R.string.pdf_loop_line_format,
                ChordProFormatter.formatClock(song.loopStartMs),
                ChordProFormatter.formatClock(song.loopEndMs),
                song.speedPercent,
                song.transposeSemitones,
            )
        canvas.drawText(loopLine, 42f, 96f, metaPaint)
        canvas.drawLine(42f, 110f, 553f, 110f, accentPaint)

        val sectionPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#181715")
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
            }
        var y = drawPdfChordTimeline(canvas, locCtx, song, sectionPaint, metaPaint)

        val uniqueChords = song.chords.distinctBy { it.symbol }.take(6)
        if (uniqueChords.isNotEmpty()) {
            y += 16f
            canvas.drawText(locCtx.getString(R.string.pdf_section_voicings), 42f, y, sectionPaint)
            y += 18f
            uniqueChords.forEachIndexed { idx, chord ->
                val col = idx % 3
                val row = idx / 3
                val boxX = 42f + col * 170f
                val boxY = y + row * 124f
                val voicing = ChordVoicingLibrary.guitarVoicing(chord.symbol, chord.rootPitchClass, chord.quality)
                drawPdfFretboard(canvas, voicing, boxX, boxY)
            }
            y += ((uniqueChords.size + 2) / 3) * 124f
        }

        if (song.notes.isNotBlank()) {
            y += 16f
            canvas.drawText(locCtx.getString(R.string.pdf_section_notes), 42f, y, sectionPaint)
            y += 18f
            song.notes.chunked(78).take(6).forEach { line ->
                canvas.drawText(line, 42f, y, metaPaint)
                y += 16f
            }
        }
    }

    private fun drawPdfChordTimeline(
        canvas: android.graphics.Canvas,
        locCtx: Context,
        song: SongPracticePreset,
        sectionPaint: Paint,
        metaPaint: Paint,
    ): Float {
        canvas.drawText(locCtx.getString(R.string.pdf_section_chords), 42f, 138f, sectionPaint)
        val chordLines = song.chords.chunked(4)
        var y = 164f
        if (chordLines.isEmpty()) {
            canvas.drawText(locCtx.getString(R.string.pdf_empty_chords), 42f, y, metaPaint)
            return y + 24f
        }
        chordLines.take(10).forEach { row ->
            val startClock = ChordProFormatter.formatClock(row.first().startMs)
            val line = "[$startClock]  " + row.joinToString("   |   ") { it.symbol }
            canvas.drawText(line, 42f, y, metaPaint)
            y += 20f
        }
        return y
    }

    private fun drawPdfFretboard(canvas: android.graphics.Canvas, voicing: FrettedVoicing, x: Float, y: Float) {
        val labelPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#181715")
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
            }
        val gridPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A7467")
                strokeWidth = 1f
            }
        val dotPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B45309")
            }

        canvas.drawText(voicing.chordSymbol, x + 28f, y + 12f, labelPaint)
        val top = y + 26f
        val left = x + 10f
        val width = 80f
        val height = 72f
        val strSpacing = width / (voicing.stringCount - 1)
        val fretSpacing = height / 4f

        for (s in 0 until voicing.stringCount) {
            val sx = left + s * strSpacing
            canvas.drawLine(sx, top, sx, top + height, gridPaint)
        }
        for (f in 0..4) {
            val fy = top + f * fretSpacing
            canvas.drawLine(left, fy, left + width, fy, gridPaint)
        }
        voicing.frets.forEachIndexed { sIdx, fret ->
            val sx = left + sIdx * strSpacing
            if (fret > 0) {
                val rel = (fret - voicing.baseFret + 1).coerceIn(1, 4)
                val cy = top + (rel - 0.5f) * fretSpacing
                canvas.drawCircle(sx, cy, 4.5f, dotPaint)
            }
        }
    }

    private fun slugify(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "fretpulse_track" }
}
