package lt.cekiukas.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Suspaudžia pasirinktą arba nufotografuotą nuotrauką į lengvą JPEG (~1200 px, kokybė 75 %)
 * ir išsaugo vidinėje atmintyje `filesDir/expense_attachments/`.
 */
object ExpenseAttachmentHelper {

    private const val MAX_LONG_EDGE_PX = 1200
    private const val JPEG_QUALITY = 75

    fun createTempCameraUri(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera_attachments").apply { if (!exists()) mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    suspend fun compressAndSaveToInternal(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver

                // 1) EXIF pasukimas
                val rotationDegrees = runCatching {
                    resolver.openInputStream(sourceUri)?.use { stream ->
                        val exif = ExifInterface(stream)
                        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                    } ?: 0f
                }.getOrDefault(0f)

                // 2) Matmenys ir saugus inSampleSize (Galaxy A10 RAM apsauga)
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                    ?: throw IllegalStateException("Nepavyko atidaryti nuotraukos.")

                val srcW = boundsOpts.outWidth
                val srcH = boundsOpts.outHeight
                if (srcW <= 0 || srcH <= 0) {
                    throw IllegalStateException("Nepalaikomas vaizdo failas.")
                }

                var sampleSize = 1
                var maxDim = max(srcW, srcH)
                while (maxDim / (sampleSize * 2) >= MAX_LONG_EDGE_PX) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                var workingBitmap = resolver.openInputStream(sourceUri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: throw IllegalStateException("Nepavyko nuskaityti nuotraukos.")

                // 3) Pasukimas pagal EXIF
                if (rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    val rotated = Bitmap.createBitmap(
                        workingBitmap,
                        0,
                        0,
                        workingBitmap.width,
                        workingBitmap.height,
                        matrix,
                        true
                    )
                    if (rotated !== workingBitmap) {
                        workingBitmap.recycle()
                        workingBitmap = rotated
                    }
                }

                // 4) Tikslus sumažinimas iki <= 1200 px ilgesniosios kraštinės
                val curMax = max(workingBitmap.width, workingBitmap.height)
                if (curMax > MAX_LONG_EDGE_PX) {
                    val scale = MAX_LONG_EDGE_PX.toFloat() / curMax.toFloat()
                    val targetW = (workingBitmap.width * scale).toInt().coerceAtLeast(1)
                    val targetH = (workingBitmap.height * scale).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(workingBitmap, targetW, targetH, true)
                    if (scaled !== workingBitmap) {
                        workingBitmap.recycle()
                        workingBitmap = scaled
                    }
                }

                // 5) Išsaugojimas į filesDir/expense_attachments/
                val outDir = File(context.filesDir, "expense_attachments").apply { if (!exists()) mkdirs() }
                val outFile = File(outDir, "expense_${System.currentTimeMillis()}.jpg")
                try {
                    FileOutputStream(outFile).use { fos ->
                        workingBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                        fos.flush()
                    }
                } finally {
                    workingBitmap.recycle()
                }
                outFile.absolutePath
            }
        }
}
