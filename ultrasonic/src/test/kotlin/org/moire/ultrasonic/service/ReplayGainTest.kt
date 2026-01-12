/*
 * ReplayGainTest.kt
 * Copyright (C) 2009-2026 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.service

import android.net.Uri
import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import kotlin.math.pow
import org.amshove.kluent.shouldBeEqualTo
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Answers
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.moire.ultrasonic.imageloader.COVER_ART_PATH
import org.moire.ultrasonic.imageloader.QUERY_ID
import org.moire.ultrasonic.imageloader.SCHEME
import org.moire.ultrasonic.imageloader.SIZE
import org.moire.ultrasonic.imageloader.createLoadCoverArtRequest
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReplayGainTest {
    private val mockPlayer: Player = mock()

    @Test
    fun `empty metadata`() {
        val metadata = Metadata()
        applyReplayGain(ReplayGainType.TrackGainWithFallback, mockPlayer, metadata)
        verify(mockPlayer).volume = 1f
    }

    @Test
    fun `id3 replaygain_track_gain`() {
        val replayGain = -1f
        val entry =
            TextInformationFrame(
                "id",
                "repLaygain_Track_gain",
                listOf<String>(replayGain.toString())
            )
        applyReplayGain(ReplayGainType.TrackGainWithFallback, mockPlayer, Metadata(entry))
        val expectedVolume = 10f.pow(replayGain / 20f)
        verify(mockPlayer).volume = expectedVolume
    }

    @Test
    fun `id3 replaygain_album_gain`() {
        val replayGain = -2.1f
        val entry =
            TextInformationFrame(
                "id",
                "repLaygain_albUm_gain",
                listOf<String>(replayGain.toString())
            )
        applyReplayGain(ReplayGainType.TrackGainWithFallback, mockPlayer, Metadata(entry))
        val expectedVolume = 10f.pow(replayGain / 20f)
        verify(mockPlayer).volume = expectedVolume
    }

    @Test
    fun `VorbisComment r128_track_gain`() {
        val replayGain = -32.7f
        val r128Gain = replayGain * 256f
        val entry =
            VorbisComment("r128_Track_gain", r128Gain.toString())
        applyReplayGain(ReplayGainType.TrackGainWithFallback, mockPlayer, Metadata(entry))
        val expectedVolume = 10f.pow(replayGain / 20f)
        verify(mockPlayer).volume = expectedVolume
    }

    @Test
    fun `VorbisComment r128_album_gain`() {
        val replayGain = -1.2f
        val r128Gain = replayGain * 256f
        val entry =
            VorbisComment("R128_album_gain", r128Gain.toString())
        applyReplayGain(ReplayGainType.TrackGainWithFallback, mockPlayer, Metadata(entry))
        val expectedVolume = 10f.pow(replayGain / 20f)
        verify(mockPlayer).volume = expectedVolume
    }
}
