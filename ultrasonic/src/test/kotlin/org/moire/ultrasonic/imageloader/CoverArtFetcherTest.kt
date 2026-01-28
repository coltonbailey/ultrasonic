/*
 * CoverArtFetcherTest.kt
 * Copyright (C) 2009-2026 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.imageloader

import android.content.Context
import android.os.Environment
import androidx.test.core.app.ApplicationProvider
import coil3.decode.DataSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import org.amshove.kluent.shouldBeEqualTo
import org.amshove.kluent.shouldNotBe
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.mockito.Answers
import org.mockito.Mockito.`when`
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.moire.ultrasonic.api.subsonic.SubsonicAPIClient
import org.moire.ultrasonic.api.subsonic.response.StreamResponse
import org.moire.ultrasonic.util.FileUtil
import org.robolectric.RobolectricTestRunner
import retrofit2.Response
import timber.log.Timber

@RunWith(RobolectricTestRunner::class)
class CoverArtFetcherTest : KoinTest {
    private val mockApiClient: SubsonicAPIClient = mock(defaultAnswer = Answers.RETURNS_DEEP_STUBS)
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val imageLoader = coil3.ImageLoader.Builder(context).build()

    @Before
    fun setUp() {
        startKoin {
            modules(
                module {
                    single { mockApiClient }
                }
            )
        }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `Should throw IOException when request to api failed`() = runTest {
        val fetcher = CoverArtFetcher.Factory().create(
            CoverArtRequest("some", "-1", 0),
            Options(context),
            imageLoader
        )

        val streamResponse = StreamResponse(null, null, 500)
        FileUtil.cachedUltrasonicDirectory = File(
            Environment.getExternalStorageDirectory(), "Android/data/org.moire.ultrasonic"
        )

        whenever(
            mockApiClient.toStreamResponse(any())
        ).thenReturn(streamResponse)

        var thrown = false
        try {
            fetcher.fetch()
        } catch (ioException: IOException) {
            thrown = true
            Timber.d("Caught expected exception: %s", ioException)
        }
        thrown shouldBeEqualTo true
    }

    @Test
    fun `Should load bitmap from network`() = runTest {
        val id = "id"
        val size = 0
        val fetcher = CoverArtFetcher.Factory().create(
            CoverArtRequest(id, "someCacheKey.jpg", size),
            Options(context),
            imageLoader
        )

        // Prepare both a good and bad stream response.
        val badStreamResponse = StreamResponse(null, null, 500)
        val goodStreamResponse = StreamResponse(
            loadResourceStream("Big_Buck_Bunny.jpeg"),
            apiError = null,
            responseHttpCode = 200
        )
        FileUtil.cachedUltrasonicDirectory = File(
            Environment.getExternalStorageDirectory(), "Android/data/org.moire.ultrasonic"
        )

        // Have getCoverArt() return a known response.
        val mockResponse: Response<ResponseBody> = mock()
        `when`(mockApiClient.api.getCoverArt(id, size.toLong()).execute()).thenReturn(mockResponse)

        // Setup so that by default we return a bad response and fail the test and only send the
        // good response if the known response is passed on from getCoverArt(). This tests that
        // we're actually calling the correct subsonic API with the correct arguments.
        whenever(
            mockApiClient.toStreamResponse(any())
        ).thenReturn(badStreamResponse)
        `when`(
            mockApiClient.toStreamResponse(mockResponse)
        ).thenReturn(goodStreamResponse)

        // Run the fetch and validate the result.
        val result = fetcher.fetch() as SourceFetchResult
        result.dataSource shouldBeEqualTo DataSource.NETWORK
        result.source shouldNotBe null
    }

    // TODO(spacewoodchuck): Test fetching from disk.
}
