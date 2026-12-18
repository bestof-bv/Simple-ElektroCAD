package com.simpleelektrocad.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

object Photos {
    /** A fresh file + content Uri for the camera app to write a full-resolution photo into. */
    fun newCaptureUri(ctx: Context): Uri {
        val dir = File(ctx.cacheDir, "photos").apply { mkdirs() }
        val f = File(dir, "board_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    }

    /**
     * Loads an image, applies EXIF rotation and scales it so the long side is at most [maxSide] px
     * (enough to read labels, small enough for the API), then returns base64 JPEG.
     */
    fun toBase64Jpeg(ctx: Context, uri: Uri, maxSide: Int = 1800): String {
        val out = ByteArrayOutputStream()
        toBitmap(ctx, uri, maxSide).compress(Bitmap.CompressFormat.JPEG, 88, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** Loads an image upright (EXIF rotation applied) with the long side at most [maxSide] px. */
    fun toBitmap(ctx: Context, uri: Uri, maxSide: Int): Bitmap {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp0 = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: error("Не удалось открыть изображение")
        val rotation = runCatching {
            cr.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        }.getOrDefault(0)
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp0.width, bmp0.height))
        val m = Matrix().apply { if (rotation != 0) postRotate(rotation.toFloat()); postScale(scale, scale) }
        return Bitmap.createBitmap(bmp0, 0, 0, bmp0.width, bmp0.height, m, true)
    }
}
