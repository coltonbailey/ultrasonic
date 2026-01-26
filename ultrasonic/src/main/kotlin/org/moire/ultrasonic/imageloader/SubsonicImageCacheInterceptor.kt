/*
 * SubsonicImageCacheInterceptor.kt
 * Copyright (C) 2009-2026 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.imageloader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.memory.MemoryCache
import coil3.request.ImageResult
import coil3.request.SuccessResult
import java.io.File
import org.moire.ultrasonic.util.FileUtil
import org.moire.ultrasonic.util.FileUtil.SUFFIX_LARGE
import org.moire.ultrasonic.util.FileUtil.SUFFIX_SMALL
import org.moire.ultrasonic.util.Util
import timber.log.Timber

class SubsonicImageCacheInterceptor(private val memoryCache: MemoryCache) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val subsonicImageRequest = chain.request.data as? SubsonicImageRequest
        if (subsonicImageRequest == null || subsonicImageRequest.cacheKey == null) {
            return chain.withRequest(chain.request).proceed()
        }
        Timber.d("Checking pinned file image cache")
        // Check if the image is cached.
        var result =
            getCachedImage(subsonicImageRequest.cacheKey, subsonicImageRequest.size, chain.request)
        if (result != null) return result
        // The image wasn't cached check if we have it cached in a larger size.
        val largeKey = subsonicImageRequest.cacheKey.replace(SUFFIX_SMALL, SUFFIX_LARGE)
        if (largeKey == subsonicImageRequest.cacheKey) {
            // We were already checking for the large image, proceed with the network request for
            // the image.
            return chain.withRequest(chain.request).proceed()
        }
        result = getCachedImage(largeKey, subsonicImageRequest.size, chain.request)
        if (result != null) return result
        // Still didn't find the image in the cache, fetch it from the network.
        return chain.withRequest(chain.request).proceed()
    }

    private fun getCachedImage(
        key: String,
        size: Int,
        request: coil3.request.ImageRequest
    ): SuccessResult? {
        // First try to find the image in the coil memory cache.
        val value = memoryCache[MemoryCache.Key(key)]
        if (value != null) {
            return SuccessResult(value.image, request, DataSource.MEMORY_CACHE)
        }
        // We didn't find the image in the coil memory cache, check our disk cache.
        val bitmap = getAlbumArtBitmapFromDisk(key, size) ?: return null
        // Found the image on disk, put it in the memory cache before we return it.
        val image = bitmap.asImage()
        // TODO(spacewoodchuck): Do we need to instruct coil not to put this in its disk cache? We
        // already have it in our disk cache.
        memoryCache[MemoryCache.Key(key)] = MemoryCache.Value(image)
        return SuccessResult(image, request, DataSource.DISK)
    }

    private fun getAlbumArtBitmapFromDisk(filename: String, size: Int?): Bitmap? {
        val albumArtFile = FileUtil.getAlbumArtFile(filename)
        val bitmap: Bitmap? = null
        if (File(albumArtFile).exists()) {
            return getBitmapFromDisk(albumArtFile, size, bitmap)
        }
        return null
    }

    private fun getBitmapFromDisk(path: String, size: Int?, bitmap: Bitmap?): Bitmap? {
        var bitmap1 = bitmap
        val opt = BitmapFactory.Options()
        if (size != null && size > 0) {
            // With this flag we only calculate the size first
            opt.inJustDecodeBounds = true

            // Decode the size
            BitmapFactory.decodeFile(path, opt)

            // Now set the remaining flags
            opt.inSampleSize = Util.calculateInSampleSize(
                opt,
                size,
                Util.getScaledHeight(opt.outHeight.toDouble(), opt.outWidth.toDouble(), size)
            )

            // Enable real decoding
            opt.inJustDecodeBounds = false
        }
        try {
            bitmap1 = BitmapFactory.decodeFile(path, opt)
        } catch (expected: Exception) {
            Timber.e(expected, "Exception in BitmapFactory.decodeFile()")
        }
        return bitmap1
    }
}
