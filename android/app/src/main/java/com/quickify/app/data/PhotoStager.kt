package com.quickify.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.max

/**
 * Turns a picked image into a small upright JPEG in the app cache, ready to upload.
 * Doing this on the phone means a 6 MB camera photo never hits the API's size limit, and
 * re-encoding drops the EXIF block (which can contain the GPS position of the customer's home).
 * Blocking work: call from Dispatchers.IO.
 */
object PhotoStager {

    private const val TAG = "PhotoStager"
    private const val MAX_EDGE = 1600
    private const val JPEG_QUALITY = 85

    enum class Problem { NotAnImage, Unreadable }

    sealed interface Result {
        class Ok(val path: String) : Result
        class Bad(val problem: Problem) : Result
    }

    fun stage(context: Context, uri: Uri): Result {
        val resolver = context.contentResolver
        return try {
            // Pass 1: read only the dimensions, so a huge photo is not loaded at full size
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val opened = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
                true
            } ?: false
            if (!opened) return Result.Bad(Problem.Unreadable)
            // BitmapFactory reports -1 when the bytes are not an image it understands
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return Result.Bad(Problem.NotAnImage)

            // Pass 2: decode at a power-of-two reduction that stays at or above the target size
            val longest = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (longest / (sample * 2) >= MAX_EDGE) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return Result.Bad(Problem.Unreadable)

            // Cameras store sideways pixels plus an EXIF rotation flag; apply it so the photo is upright
            val rotation = resolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0
            val scale = MAX_EDGE.toFloat() / max(decoded.width, decoded.height)
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                if (rotation != 0) postRotate(rotation.toFloat())
            }
            val finished = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (finished !== decoded) decoded.recycle()

            val dir = File(context.cacheDir, "request_photos").apply { mkdirs() }
            val out = File(dir, "${UUID.randomUUID()}.jpg")
            FileOutputStream(out).use { finished.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            finished.recycle()

            Log.d(TAG, "Staged photo, ${out.length() / 1024} KB")
            Result.Ok(out.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "Could not stage the picked photo", e)
            Result.Bad(Problem.Unreadable)
        }
    }

    private fun exifRotation(stream: InputStream): Int = try {
        when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } catch (e: Exception) {
        0
    }
}