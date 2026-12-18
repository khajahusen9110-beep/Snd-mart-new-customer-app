package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Marketplace photos are shrunk on the phone to about this size, so they upload and open in a moment. */
internal const val MARKET_PHOTO_MAX_BYTES = 50_000

/** A marketplace video can be at most this big (the server accepts a little more, 6 MB). */
internal const val MARKET_VIDEO_MAX_BYTES = 5_000_000L

private val LONG_SIDES = intArrayOf(1024, 896, 768, 640, 512, 420)
private val QUALITIES = intArrayOf(68, 55, 44, 34)

/**
 * Shrinks a picked or captured photo to [maxBytes] (about 40-50 KB): the biggest size and best quality that still fits.
 * Rotation from the camera is applied, so the picture is never sideways. Returns null if the photo cannot be read.
 */
internal suspend fun compressMarketPhoto(context: Context, uri: Uri, maxBytes: Int = MARKET_PHOTO_MAX_BYTES): ByteArray? = withContext(Dispatchers.Default) {
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= LONG_SIDES[0]) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@withContext null
        val degrees = try {
            context.contentResolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) { 0 }
        val upright = if (degrees != 0) Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(degrees.toFloat()) }, true) else decoded
        fitBitmap(upright, maxBytes)
    } catch (_: Exception) {
        null
    }
}

/** The pure part: scale down step by step, and lower the quality step by step, until it fits [maxBytes]. */
internal fun fitBitmap(src: Bitmap, maxBytes: Int): ByteArray {
    var last = ByteArray(0)
    val long = maxOf(src.width, src.height)
    for (side in LONG_SIDES) {
        val scale = minOf(1f, side.toFloat() / long)
        val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, maxOf(1, (src.width * scale).toInt()), maxOf(1, (src.height * scale).toInt()), true) else src
        for (q in QUALITIES) {
            last = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray()
            if (last.size <= maxBytes) return last
        }
    }
    return last
}

/**
 * A "fingerprint" of a picture that stays almost the same when the picture is shrunk or re-saved (dHash, 64 bits).
 * The server compares fingerprints to catch the same photo posted by two different sellers.
 */
internal suspend fun perceptualHash(jpeg: ByteArray): Long? = withContext(Dispatchers.Default) {
    try {
        val bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return@withContext null
        val small = Bitmap.createScaledBitmap(bmp, 9, 8, true)
        val gray = IntArray(72) { i ->
            val c = small.getPixel(i % 9, i / 9)
            (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        }
        dHash(gray)
    } catch (_: Exception) {
        null
    }
}

/** 9 x 8 grey values -> 64 bits: each bit says if a pixel is brighter than its right neighbour. */
internal fun dHash(gray: IntArray): Long {
    var h = 0L
    for (y in 0 until 8) for (x in 0 until 8) {
        h = (h shl 1) or (if (gray[y * 9 + x] > gray[y * 9 + x + 1]) 1L else 0L)
    }
    return h
}

internal fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)
