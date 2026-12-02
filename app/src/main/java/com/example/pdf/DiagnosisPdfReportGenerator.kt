package com.example.pdf

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.LocalAgronomyDataset
import com.example.model.Diagnosis
import com.example.model.PdfExportState
import com.example.model.UrgencyLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object DiagnosisPdfReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2).toInt()
    private const val FOOTER_RESERVED = 44f

    private const val COLOR_VERDE_BOSQUE = 0xFF1B4332.toInt()
    private const val COLOR_VERDE_HOJA = 0xFF2D6A4F.toInt()
    private const val COLOR_VERDE_MENTA = 0xFFD8F3DC.toInt()
    private const val COLOR_DORADO_ALTIPLANO = 0xFFE9A825.toInt()
    private const val COLOR_DORADO_SUAVE = 0xFFFFF8E1.toInt()
    private const val COLOR_TERRACOTA = 0xFFC85A32.toInt()
    private const val COLOR_AZUL_CIELO = 0xFF1D6FA5.toInt()
    private const val COLOR_AZUL_SUAVE = 0xFFE3F2FD.toInt()
    private const val COLOR_FONDO_CARD = 0xFFF8FAF9.toInt()
    private const val COLOR_BORDE_SUTIL = 0xFFDCE5DF.toInt()
    private const val COLOR_TEXTO = 0xFF1A241E.toInt()
    private const val COLOR_TEXTO_SUAVE = 0xFF4A5A50.toInt()

    internal interface PdfPageBackend : AutoCloseable {
        fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas
        fun endPage()
        fun writeTo(output: OutputStream)
    }

    private class AndroidPdfPageBackend : PdfPageBackend {
        private val document = PdfDocument()
        private var currentPage: PdfDocument.Page? = null

        override fun beginPage(width: Int, height: Int, pageNumber: Int): Canvas {
            val info = PdfDocument.PageInfo.Builder(width, height, pageNumber).create()
            val page = document.startPage(info)
            currentPage = page
            return page.canvas
        }

        override fun endPage() {
            currentPage?.let {
                document.finishPage(it)
                currentPage = null
            }
        }

        override fun writeTo(output: OutputStream) {
            document.writeTo(output)
        }

        override fun close() {
            runCatching { endPage() }
            document.close()
        }
    }

    @Volatile
    internal var defaultBackendFactory: () -> PdfPageBackend = { AndroidPdfPageBackend() }

    internal fun resetDefaultBackendForTest() {
        defaultBackendFactory = { AndroidPdfPageBackend() }
    }

    suspend fun generateDiagnosisPdfReport(
        context: Context,
        diagnosis: Diagnosis,
        creatorCredit: String,
        customLogoPath: String?
    ): PdfExportState.Ready = generateDiagnosisPdfReport(
        context = context,
        diagnosis = diagnosis,
        creatorCredit = creatorCredit,
        customLogoPath = customLogoPath,
        backendFactory = defaultBackendFactory
    )

    internal suspend fun generateDiagnosisPdfReport(
        context: Context,
        diagnosis: Diagnosis,
        creatorCredit: String,
        customLogoPath: String?,
        backendFactory: () -> PdfPageBackend
    ): PdfExportState.Ready = withContext(Dispatchers.IO) {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        pruneOldCachedReports(reportsDir)

        val dateSlug = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            .format(Date(diagnosis.createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()))
        val cropSlug = sanitizeFileSegment(diagnosis.cropName).ifBlank { "cultivo" }
        val fileName = "jarka_yapu_${cropSlug}_${dateSlug}.pdf"
        val outputFile = File(reportsDir, fileName)

        val logoBitmap = loadLogoBitmap(context, customLogoPath)
        val cropPhoto = loadDiagnosisVisual(context, diagnosis)

        val backend = backendFactory()
        try {
            val composer = PdfComposer(
                backend = backend,
                diagnosis = diagnosis,
                creatorCredit = creatorCredit.ifBlank { "Jark'a Yapu · Provincia Aroma" },
                logoBitmap = logoBitmap
            )
            composer.renderFullReport(cropPhoto)
            FileOutputStream(outputFile).use { fos ->
                backend.writeTo(fos)
            }
        } finally {
            runCatching { backend.close() }
            runCatching { logoBitmap?.recycle() }
            runCatching { cropPhoto?.bitmap?.recycle() }
        }

        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outputFile
        )

        PdfExportState.Ready(
            filePath = outputFile.absolutePath,
            shareUriString = shareUri.toString(),
            fileName = fileName,
            cropTitle = diagnosis.cropName,
            problemTitle = diagnosis.commonName
        )
    }

    /**
     * Guarda el archivo PDF en Descargas/JarkaYapu en Android 10+ (API 29+) sin permisos de almacenamiento.
     * En versiones anteriores (API 24-28) devuelve `null` para solicitar el selector SAF (`CreateDocument`).
     */
    suspend fun savePdfToDownloads(
        context: Context,
        sourceFilePath: String,
        fileName: String
    ): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(sourceFilePath)
            require(sourceFile.exists() && sourceFile.length() > 0L) {
                "El archivo PDF temporal no está disponible."
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return@runCatching null
            }

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/JarkaYapu"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val destinationUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("No se pudo crear el archivo en Descargas.")

            try {
                resolver.openOutputStream(destinationUri)?.use { output ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(output)
                    }
                } ?: error("No se pudo abrir el flujo de escritura en Descargas.")

                val publishValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(destinationUri, publishValues, null, null)
                "Descargas/JarkaYapu/$fileName"
            } catch (t: Throwable) {
                runCatching { resolver.delete(destinationUri, null, null) }
                throw t
            }
        }
    }

    suspend fun copyPdfToUri(
        context: Context,
        sourceFilePath: String,
        targetUri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(sourceFilePath)
            require(sourceFile.exists() && sourceFile.length() > 0L) {
                "El archivo PDF temporal no está disponible."
            }
            context.contentResolver.openOutputStream(targetUri)?.use { output ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(output)
                }
            } ?: error("No se pudo escribir en la ubicación seleccionada.")
            Unit
        }
    }

    fun buildSharePdfIntent(
        context: Context,
        shareUriString: String,
        cropTitle: String,
        problemTitle: String
    ): Intent {
        val uri = Uri.parse(shareUriString)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                "Reporte Diagnóstico Jark'a Yapu - $cropTitle"
            )
            putExtra(
                Intent.EXTRA_TEXT,
                "Reporte técnico agrícola de $cropTitle ($problemTitle) generado con Jark'a Yapu."
            )
            clipData = ClipData.newRawUri("Reporte PDF Jark'a Yapu", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(
            sendIntent,
            context.getString(R.string.pdf_share_chooser_title)
        ).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildOpenPdfIntent(
        context: Context,
        shareUriString: String
    ): Intent {
        val uri = Uri.parse(shareUriString)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(
            viewIntent,
            context.getString(R.string.pdf_open_chooser_title)
        ).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun pruneOldCachedReports(reportsDir: File) {
        val files = reportsDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.drop(12).forEach { old -> runCatching { old.delete() } }
    }

    private fun sanitizeFileSegment(raw: String): String {
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return normalized
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
    }

    private data class LoadedVisual(
        val bitmap: Bitmap,
        val isCapturedPhoto: Boolean
    )

    private fun loadLogoBitmap(context: Context, customLogoPath: String?): Bitmap? {
        if (!customLogoPath.isNullOrBlank()) {
            val file = File(customLogoPath)
            if (file.exists()) {
                decodeSampledFromFile(file.absolutePath, 128, 128)?.let { return it }
            }
        }
        return decodeSampledFromResource(context, R.drawable.jarka_launcher_icon_fg, 128, 128)
    }

    private fun loadDiagnosisVisual(context: Context, diagnosis: Diagnosis): LoadedVisual? {
        val photoRaw = diagnosis.photoUri
        if (!photoRaw.isNullOrBlank()) {
            val photoUri = runCatching { Uri.parse(photoRaw) }.getOrNull()
            val decoded = when {
                photoUri?.scheme == "file" && !photoUri.path.isNullOrBlank() ->
                    decodeSampledFromFile(photoUri.path!!, 640, 420)
                photoUri != null && !photoUri.scheme.isNullOrBlank() ->
                    decodeSampledFromUri(context, photoUri, 640, 420)
                else ->
                    decodeSampledFromFile(photoRaw, 640, 420)
            }
            if (decoded != null) {
                return LoadedVisual(bitmap = decoded, isCapturedPhoto = true)
            }
        }

        val fallbackRes = LocalAgronomyDataset.findReferenceResByKey(diagnosis.referenceResKey)
            ?: when {
                diagnosis.cropName.contains("Quinua", ignoreCase = true) ->
                    LocalAgronomyDataset.findReferenceResByKey("img_quinua_ref")
                diagnosis.cropName.contains("Papa", ignoreCase = true) ->
                    LocalAgronomyDataset.findReferenceResByKey("img_papa_ref")
                diagnosis.cropName.contains("Zanahoria", ignoreCase = true) ->
                    LocalAgronomyDataset.findReferenceResByKey("img_zanahoria_ref")
                else -> null
            }

        if (fallbackRes != null) {
            decodeSampledFromResource(context, fallbackRes, 640, 420)?.let {
                return LoadedVisual(bitmap = it, isCapturedPhoto = false)
            }
        }
        return null
    }

    private fun decodeSampledFromFile(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, reqWidth, reqHeight)
            opts.inJustDecodeBounds = false
            BitmapFactory.decodeFile(path, opts)
        }.getOrNull()
    }

    private fun decodeSampledFromUri(context: Context, uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    boundsOpts.outWidth,
                    boundsOpts.outHeight,
                    reqWidth,
                    reqHeight
                )
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }

    private fun decodeSampledFromResource(
        context: Context,
        resId: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, reqWidth, reqHeight)
            opts.inJustDecodeBounds = false
            BitmapFactory.decodeResource(context.resources, resId, opts)
        }.getOrNull()
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }

    private class PdfComposer(
        private val backend: PdfPageBackend,
        private val diagnosis: Diagnosis,
        private val creatorCredit: String,
        private val logoBitmap: Bitmap?
    ) {
        private var canvas: Canvas? = null
        private var pageNumber = 0
        private var cursorY = MARGIN

        private val dateFormatted = SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("es", "BO"))
            .format(Date(diagnosis.createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()))

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        private val titleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_VERDE_MENTA
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        private val sectionTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_VERDE_HOJA
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_VERDE_BOSQUE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subheadBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXTO
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val italicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXTO_SUAVE
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXTO
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        private val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXTO
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val smallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXTO_SUAVE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        fun renderFullReport(cropPhoto: LoadedVisual?) {
            startNewPage(isFirstPage = true)
            renderBlock1Identification(cropPhoto)
            renderBlock2Urgency()
            renderBlock3Treatments()
            renderBlock4CulturalPrevention()
            renderBlock5Ecosystem()
            finishCurrentPage()
        }

        private fun startNewPage(isFirstPage: Boolean) {
            finishCurrentPage()
            pageNumber += 1
            val c = backend.beginPage(PAGE_WIDTH, PAGE_HEIGHT, pageNumber)
            canvas = c

            c.drawColor(Color.WHITE)
            if (isFirstPage) {
                drawPrimaryHeader(c)
            } else {
                drawContinuationHeader(c)
            }
        }

        private fun finishCurrentPage() {
            val c = canvas ?: return
            drawFooter(c)
            backend.endPage()
            canvas = null
        }

        private fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > PAGE_HEIGHT - FOOTER_RESERVED) {
                startNewPage(isFirstPage = false)
            }
        }

        private fun drawPrimaryHeader(c: Canvas) {
            val headerBottom = MARGIN + 78f
            fillPaint.color = COLOR_VERDE_BOSQUE
            c.drawRoundRect(
                RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, headerBottom),
                12f,
                12f,
                fillPaint
            )

            // Franja dorada decorativa inferior
            fillPaint.color = COLOR_DORADO_ALTIPLANO
            c.drawRoundRect(
                RectF(MARGIN + 12f, headerBottom - 5f, PAGE_WIDTH - MARGIN - 12f, headerBottom - 1.5f),
                2f,
                2f,
                fillPaint
            )

            var textStartX = MARGIN + 14f
            if (logoBitmap != null) {
                val logoBox = RectF(MARGIN + 12f, MARGIN + 14f, MARGIN + 58f, MARGIN + 60f)
                fillPaint.color = COLOR_VERDE_MENTA
                c.drawOval(logoBox, fillPaint)
                val destRect = Rect(
                    (logoBox.left + 3f).toInt(),
                    (logoBox.top + 3f).toInt(),
                    (logoBox.right - 3f).toInt(),
                    (logoBox.bottom - 3f).toInt()
                )
                c.drawBitmap(logoBitmap, null, destRect, null)
                textStartX = MARGIN + 68f
            }

            c.drawText("Jark'a Yapu", textStartX, MARGIN + 30f, titleTextPaint)
            c.drawText(
                "Reporte Técnico de Diagnóstico Agrícola",
                textStartX,
                MARGIN + 46f,
                headerSubPaint
            )
            c.drawText(
                creatorCredit.take(48),
                textStartX,
                MARGIN + 60f,
                headerSubPaint
            )

            val rightPaint = TextPaint(headerSubPaint).apply {
                textAlign = Paint.Align.RIGHT
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rightSub = TextPaint(headerSubPaint).apply {
                textAlign = Paint.Align.RIGHT
                color = COLOR_DORADO_ALTIPLANO
            }
            val rightX = PAGE_WIDTH - MARGIN - 14f
            val locationHeader = if (diagnosis.departmentName.isNotBlank()) {
                "${diagnosis.effectiveMunicipalityName} · ${diagnosis.departmentName}"
            } else {
                "${diagnosis.effectiveMunicipalityName} (${diagnosis.municipality.altitudeMeters} m s.n.m.)"
            }
            c.drawText(
                locationHeader,
                rightX,
                MARGIN + 32f,
                rightPaint
            )
            c.drawText(dateFormatted, rightX, MARGIN + 48f, rightSub)
            val sourceLabel = if (diagnosis.isFromCloudAi) "Análisis IA en la Nube" else "Guía Agronómica Offline"
            c.drawText(sourceLabel, rightX, MARGIN + 62f, headerSubPaint)

            cursorY = headerBottom + 14f
        }

        private fun drawContinuationHeader(c: Canvas) {
            fillPaint.color = COLOR_VERDE_BOSQUE
            c.drawRoundRect(
                RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 26f),
                8f,
                8f,
                fillPaint
            )
            val compactPaint = TextPaint(headerSubPaint).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            c.drawText(
                "Jark'a Yapu · ${diagnosis.cropName}: ${diagnosis.commonName}",
                MARGIN + 12f,
                MARGIN + 17f,
                compactPaint
            )
            cursorY = MARGIN + 38f
        }

        private fun drawFooter(c: Canvas) {
            val footerY = PAGE_HEIGHT - 22f
            strokePaint.color = COLOR_BORDE_SUTIL
            c.drawLine(MARGIN, footerY - 12f, PAGE_WIDTH - MARGIN, footerY - 12f, strokePaint)
            val zoneFooter = if (diagnosis.departmentName.isNotBlank()) {
                diagnosis.territorialSummary()
            } else {
                "Provincia Aroma"
            }
            c.drawText(
                "Generado con Jark'a Yapu · $creatorCredit · $zoneFooter",
                MARGIN,
                footerY,
                smallPaint
            )
            val pagePaint = TextPaint(smallPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("Pág. $pageNumber", PAGE_WIDTH - MARGIN, footerY, pagePaint)
        }

        private fun renderBlock1Identification(cropPhoto: LoadedVisual?) {
            val innerWidth = CONTENT_WIDTH - 24
            val titleLayout = buildLayout(diagnosis.commonName, headlinePaint, innerWidth)
            val localLayout = buildLayout(
                "Nombre local: ${diagnosis.localName}",
                subheadBoldPaint.withColor(COLOR_TERRACOTA),
                innerWidth
            )
            val sciLayout = buildLayout(
                "${diagnosis.scientificName} · Cultivo: ${diagnosis.cropName} · Categoría: ${diagnosis.category.displayName}",
                italicPaint,
                innerWidth
            )
            val coordsText = if (diagnosis.latitude != null && diagnosis.longitude != null) {
                String.format(Locale.US, " · Lat %.4f°, Lon %.4f°", diagnosis.latitude, diagnosis.longitude)
            } else ""
            val parcelaText = diagnosis.parcelaName.ifBlank { "Parcela ${diagnosis.effectiveMunicipalityName}" }
            val locationLine = diagnosis.territorialSummary()
            val parcelaLayout = buildLayout(
                "Parcela: $parcelaText · $locationLine$coordsText",
                smallPaint,
                innerWidth
            )

            val imageHeight = if (cropPhoto != null) 142f else 0f
            val symptoms = diagnosis.observedSymptoms.ifEmpty {
                listOf("Observación visual registrada en parcela.")
            }.take(4)
            val symptomLayouts = symptoms.map { buildLayout("• $it", bodyPaint, innerWidth) }

            val totalHeight = 24f +
                titleLayout.height + 4f +
                localLayout.height + 3f +
                sciLayout.height + 4f +
                parcelaLayout.height + 8f +
                (if (imageHeight > 0f) imageHeight + 22f else 0f) +
                18f +
                symptomLayouts.sumOf { it.height + 4 }.toFloat() +
                16f

            ensureSpace(totalHeight)
            val c = canvas ?: return
            val top = cursorY
            val bottom = top + totalHeight

            drawCardContainer(c, top, bottom, COLOR_FONDO_CARD, COLOR_BORDE_SUTIL)

            var y = top + 12f
            c.drawText("BLOQUE 1 · IDENTIFICACIÓN Y CONFIRMACIÓN VISUAL", MARGIN + 12f, y + 8f, sectionTagPaint)
            y += 16f

            y = drawLayoutAt(c, titleLayout, MARGIN + 12f, y) + 3f
            y = drawLayoutAt(c, localLayout, MARGIN + 12f, y) + 2f
            y = drawLayoutAt(c, sciLayout, MARGIN + 12f, y) + 3f
            y = drawLayoutAt(c, parcelaLayout, MARGIN + 12f, y) + 8f

            if (cropPhoto != null) {
                drawAspectFittedImage(
                    c = c,
                    bitmap = cropPhoto.bitmap,
                    left = MARGIN + 12f,
                    top = y,
                    maxWidth = innerWidth.toFloat(),
                    boxHeight = imageHeight
                )
                y += imageHeight + 4f
                val caption = if (cropPhoto.isCapturedPhoto) {
                    "Fotografía enviada / capturada del cultivo"
                } else {
                    "Ilustración agronómica de referencia (${diagnosis.cropName})"
                }
                c.drawText(caption, MARGIN + 12f, y + 9f, smallPaint)
                y += 16f
            }

            c.drawText("Síntomas clave observados en parcela:", MARGIN + 12f, y + 10f, bodyBoldPaint.withColor(COLOR_VERDE_BOSQUE))
            y += 16f
            symptomLayouts.forEach { layout ->
                y = drawLayoutAt(c, layout, MARGIN + 12f, y) + 4f
            }

            cursorY = bottom + 12f
        }

        private fun renderBlock2Urgency() {
            val innerWidth = CONTENT_WIDTH - 24
            val (bg, accent) = when (diagnosis.urgency) {
                UrgencyLevel.BAJO -> 0xFFE8F5E9.toInt() to 0xFF2E7D32.toInt()
                UrgencyLevel.MEDIO -> COLOR_DORADO_SUAVE to 0xFFE65100.toInt()
                UrgencyLevel.ALTO -> 0xFFFFEBEE.toInt() to 0xFFC62828.toInt()
            }

            val urgencyLayout = buildLayout(
                "${diagnosis.urgency.label} — ${diagnosis.urgency.actionHeadline}",
                subheadBoldPaint.withColor(accent),
                innerWidth
            )
            val impactLayout = buildLayout(
                "Impacto en la cosecha: ${diagnosis.harvestImpactAlert}",
                bodyPaint,
                innerWidth
            )
            val totalHeight = 28f + urgencyLayout.height + 6f + impactLayout.height + 14f

            ensureSpace(totalHeight)
            val c = canvas ?: return
            val top = cursorY
            val bottom = top + totalHeight
            drawCardContainer(c, top, bottom, bg, accent)

            var y = top + 12f
            c.drawText("BLOQUE 2 · NIVEL DE URGENCIA Y RIESGO", MARGIN + 12f, y + 8f, sectionTagPaint.withColor(accent))
            y += 16f
            y = drawLayoutAt(c, urgencyLayout, MARGIN + 12f, y) + 6f
            drawLayoutAt(c, impactLayout, MARGIN + 12f, y)

            cursorY = bottom + 12f
        }

        private fun renderBlock3Treatments() {
            val innerWidth = CONTENT_WIDTH - 24

            // Sub-bloque 3A: Orgánico / Bioinsumo
            val orgNameLayout = buildLayout(
                "Control Orgánico / Bioinsumo: ${diagnosis.recommendedOrganic}",
                subheadBoldPaint.withColor(COLOR_VERDE_HOJA),
                innerWidth
            )
            val ingredients = diagnosis.organicIngredients.ifEmpty {
                listOf("Bioinsumo local diluido en mochila de 20 L según recomendación.")
            }
            val ingLayouts = ingredients.map { buildLayout("• $it", bodyPaint, innerWidth) }

            val steps = diagnosis.organicSteps.ifEmpty {
                listOf("Preparar la mezcla en agua limpia y colar antes de cargar la mochila de 20 L.")
            }
            val stepLayouts = steps.mapIndexed { i, step ->
                buildLayout("${i + 1}. $step", bodyPaint, innerWidth)
            }
            val appText = diagnosis.organicApplication.ifBlank {
                "Aplicar cubriendo el follaje en horas frescas sin viento fuerte."
            }
            val appLayout = buildLayout("Aplicación: $appText", bodyBoldPaint.withColor(COLOR_VERDE_BOSQUE), innerWidth)

            val organicHeight = 28f +
                orgNameLayout.height + 6f +
                16f + ingLayouts.sumOf { it.height + 3 } + 6f +
                16f + stepLayouts.sumOf { it.height + 3 } + 8f +
                appLayout.height + 14f

            ensureSpace(organicHeight)
            val cOrg = canvas ?: return
            val topOrg = cursorY
            val bottomOrg = topOrg + organicHeight
            drawCardContainer(cOrg, topOrg, bottomOrg, COLOR_FONDO_CARD, COLOR_BORDE_SUTIL)

            var y = topOrg + 12f
            cOrg.drawText("BLOQUE 3A · TRATAMIENTO ORGÁNICO (MOCHILA 20 L)", MARGIN + 12f, y + 8f, sectionTagPaint)
            y += 16f
            y = drawLayoutAt(cOrg, orgNameLayout, MARGIN + 12f, y) + 6f

            cOrg.drawText("Ingredientes:", MARGIN + 12f, y + 10f, bodyBoldPaint)
            y += 14f
            ingLayouts.forEach { layout ->
                y = drawLayoutAt(cOrg, layout, MARGIN + 12f, y) + 3f
            }
            y += 5f

            cOrg.drawText("Preparación paso a paso:", MARGIN + 12f, y + 10f, bodyBoldPaint)
            y += 14f
            stepLayouts.forEach { layout ->
                y = drawLayoutAt(cOrg, layout, MARGIN + 12f, y) + 3f
            }
            y += 6f

            drawLayoutAt(cOrg, appLayout, MARGIN + 12f, y)
            cursorY = bottomOrg + 10f

            // Sub-bloque 3B: Químico (Solo casos severos)
            val chemActiveLayout = buildLayout(
                "Principio activo: ${diagnosis.recommendedChemical}",
                subheadBoldPaint,
                innerWidth
            )
            val chemDosageLayout = buildLayout(
                "Dosis exacta (mochila 20 L): ${diagnosis.chemicalDosage}",
                bodyBoldPaint.withColor(COLOR_TERRACOTA),
                innerWidth
            )
            val chemFreqLayout = buildLayout(
                "Frecuencia: ${diagnosis.chemicalFrequency}",
                bodyPaint,
                innerWidth
            )
            val chemCarenciaLayout = buildLayout(
                "Tiempo de carencia: ${diagnosis.preHarvestDays} días antes de cosechar",
                bodyBoldPaint.withColor(0xFFC62828.toInt()),
                innerWidth
            )
            val chemSafetyLayout = buildLayout(
                "Seguridad: ${diagnosis.chemicalSafety}",
                smallPaint,
                innerWidth
            )

            val chemHeight = 28f +
                chemActiveLayout.height + 4f +
                chemDosageLayout.height + 4f +
                chemFreqLayout.height + 4f +
                chemCarenciaLayout.height + 5f +
                chemSafetyLayout.height + 14f

            ensureSpace(chemHeight)
            val cChem = canvas ?: return
            val topChem = cursorY
            val bottomChem = topChem + chemHeight
            drawCardContainer(cChem, topChem, bottomChem, COLOR_DORADO_SUAVE, COLOR_DORADO_ALTIPLANO)

            var yChem = topChem + 12f
            cChem.drawText("BLOQUE 3B · TRATAMIENTO QUÍMICO (SOLO CASOS SEVEROS)", MARGIN + 12f, yChem + 8f, sectionTagPaint.withColor(COLOR_TERRACOTA))
            yChem += 16f
            yChem = drawLayoutAt(cChem, chemActiveLayout, MARGIN + 12f, yChem) + 4f
            yChem = drawLayoutAt(cChem, chemDosageLayout, MARGIN + 12f, yChem) + 4f
            yChem = drawLayoutAt(cChem, chemFreqLayout, MARGIN + 12f, yChem) + 4f
            yChem = drawLayoutAt(cChem, chemCarenciaLayout, MARGIN + 12f, yChem) + 5f
            drawLayoutAt(cChem, chemSafetyLayout, MARGIN + 12f, yChem)

            cursorY = bottomChem + 12f
        }

        private fun renderBlock4CulturalPrevention() {
            val innerWidth = CONTENT_WIDTH - 24
            val practices = diagnosis.culturalPrevention.ifEmpty {
                listOf("Rotar cultivos andinos, realizar aporque oportuno y eliminar rastrojos infectados.")
            }
            val practiceLayouts = practices.map { buildLayout("✓ $it", bodyPaint, innerWidth) }
            val totalHeight = 28f + practiceLayouts.sumOf { it.height + 4 }.toFloat() + 12f

            ensureSpace(totalHeight)
            val c = canvas ?: return
            val top = cursorY
            val bottom = top + totalHeight
            drawCardContainer(c, top, bottom, COLOR_FONDO_CARD, COLOR_BORDE_SUTIL)

            var y = top + 12f
            c.drawText("BLOQUE 4 · PREVENCIÓN CULTURAL (SIN COSTO)", MARGIN + 12f, y + 8f, sectionTagPaint)
            y += 16f
            practiceLayouts.forEach { layout ->
                y = drawLayoutAt(c, layout, MARGIN + 12f, y) + 4f
            }

            cursorY = bottom + 12f
        }

        private fun renderBlock5Ecosystem() {
            val innerWidth = CONTENT_WIDTH - 24
            val climateText = diagnosis.crossClimateAlert.ifBlank {
                "Verifica el pronóstico de heladas, lluvia y viento de ${diagnosis.effectiveMunicipalityName} antes de asperjar."
            }
            val climateTitleLayout = buildLayout(
                "Alerta Climática Cruzada (${diagnosis.effectiveMunicipalityName})",
                subheadBoldPaint.withColor(COLOR_AZUL_CIELO),
                innerWidth
            )
            val climateBodyLayout = buildLayout(climateText, bodyPaint, innerWidth)
            val totalHeight = 28f + climateTitleLayout.height + 4f + climateBodyLayout.height + 14f

            ensureSpace(totalHeight)
            val c = canvas ?: return
            val top = cursorY
            val bottom = top + totalHeight
            drawCardContainer(c, top, bottom, COLOR_AZUL_SUAVE, COLOR_AZUL_CIELO)

            var y = top + 12f
            c.drawText("BLOQUE 5 · CONEXIÓN ECOSISTEMA JARK'A YAPU", MARGIN + 12f, y + 8f, sectionTagPaint.withColor(COLOR_AZUL_CIELO))
            y += 16f
            y = drawLayoutAt(c, climateTitleLayout, MARGIN + 12f, y) + 4f
            drawLayoutAt(c, climateBodyLayout, MARGIN + 12f, y)

            cursorY = bottom + 12f
        }

        private fun drawCardContainer(
            c: Canvas,
            top: Float,
            bottom: Float,
            fillColor: Int,
            borderColor: Int
        ) {
            val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, bottom)
            fillPaint.color = fillColor
            c.drawRoundRect(rect, 10f, 10f, fillPaint)
            strokePaint.color = borderColor
            c.drawRoundRect(rect, 10f, 10f, strokePaint)
        }

        private fun drawAspectFittedImage(
            c: Canvas,
            bitmap: Bitmap,
            left: Float,
            top: Float,
            maxWidth: Float,
            boxHeight: Float
        ) {
            val containerRect = RectF(left, top, left + maxWidth, top + boxHeight)
            fillPaint.color = Color.WHITE
            c.drawRoundRect(containerRect, 8f, 8f, fillPaint)

            val scale = min(
                (maxWidth - 8f) / max(1, bitmap.width),
                (boxHeight - 8f) / max(1, bitmap.height)
            )
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val drawLeft = left + (maxWidth - drawW) / 2f
            val drawTop = top + (boxHeight - drawH) / 2f
            val destRect = RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
            c.drawBitmap(bitmap, null, destRect, null)

            strokePaint.color = COLOR_BORDE_SUTIL
            c.drawRoundRect(containerRect, 8f, 8f, strokePaint)
        }

        private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
            val safeText = text.ifEmpty { " " }
            return StaticLayout.Builder
                .obtain(safeText, 0, safeText.length, paint, max(1, width))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(1.5f, 1.08f)
                .setIncludePad(false)
                .build()
        }

        private fun drawLayoutAt(c: Canvas, layout: StaticLayout, x: Float, y: Float): Float {
            c.save()
            c.translate(x, y)
            layout.draw(c)
            c.restore()
            return y + layout.height
        }

        private fun TextPaint.withColor(newColor: Int): TextPaint {
            return TextPaint(this).apply { color = newColor }
        }
    }
}
