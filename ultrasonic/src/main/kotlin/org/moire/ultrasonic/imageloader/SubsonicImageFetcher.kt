/*
 * SubsonicFetcher.kt
 * Copyright (C) 2009-2026 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.imageloader

import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import java.io.IOException
import okhttp3.Call
import okhttp3.OkHttpClient
import okio.buffer
import okio.source
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.moire.ultrasonic.api.subsonic.SubsonicAPIClient

data class SubsonicImageRequest(
    val id: String,
    val cacheKey: String?,
    val size: Int
)

class SubsonicImageKeyer : Keyer<SubsonicImageRequest> {
    override fun key(data: SubsonicImageRequest, options: Options): String? {
        return data.cacheKey
    }
}

class SubsonicImageFetcher(
    private val subsonicImageRequest: SubsonicImageRequest,
    private val options: Options
) : Fetcher, KoinComponent {
    private val client: SubsonicAPIClient by inject()

    override suspend fun fetch(): FetchResult {
        // Try to fetch the image from the API
        // Inverted call order, because Mockito has problems with chained calls.
        val response = client.toStreamResponse(
            client.api.getCoverArt(
                subsonicImageRequest.id,
                subsonicImageRequest.size.toLong()
            ).execute()
        )

        // Handle the response
        if (!response.hasError() && response.stream != null) {
            return SourceFetchResult(
                ImageSource(response.stream!!.source().buffer(), options.fileSystem),
                null,
                DataSource.NETWORK
            )
        }

        // Throw an error if still not successful
        throw IOException("${response.apiError}")
    }

    class Factory(
        private val callFactory: Call.Factory = OkHttpClient()
    ) : Fetcher.Factory<SubsonicImageRequest> {
        override fun create(
            data: SubsonicImageRequest,
            options: Options,
            imageLoader: coil3.ImageLoader
        ): Fetcher {
            return SubsonicImageFetcher(data, options)
        }
    }
}
