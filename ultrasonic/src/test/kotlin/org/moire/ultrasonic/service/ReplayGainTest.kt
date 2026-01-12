/*
 * ReplayGainTest.kt
 * Copyright (C) 2009-2026 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.service

import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import kotlin.math.pow
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReplayGainTest {
    private val mockPlayer: Player = mock()

    private fun expectedVolume(replayGain: Float): Float = 10f.pow(replayGain / 20f)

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
        applyReplayGain(ReplayGainType.TrackGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = expectedVolume(replayGain)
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
        applyReplayGain(ReplayGainType.AlbumGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = expectedVolume(replayGain)
    }

    @Test
    fun `VorbisComment r128_track_gain`() {
        val replayGain = -32.7f
        val r128Gain = replayGain * 256f
        val entry =
            VorbisComment("r128_Track_gain", r128Gain.toString())
        applyReplayGain(ReplayGainType.TrackGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = expectedVolume(replayGain)
    }

    @Test
    fun `VorbisComment r128_album_gain`() {
        val replayGain = -1.2f
        val r128Gain = replayGain * 256f
        val entry =
            VorbisComment("R128_album_gain", r128Gain.toString())
        applyReplayGain(ReplayGainType.AlbumGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = expectedVolume(replayGain)
    }

    @Test
    fun `VorbisComment replaygain_track_gain`() {
        val replayGain = -9.8f
        val entry =
            VorbisComment("replaygain_track_gain", replayGain.toString())
        applyReplayGain(ReplayGainType.TrackGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = expectedVolume(replayGain)
    }

    @Test
    fun `Clamp max track gain`() {
        // Positive replayGain values should clamp to max volume.
        val replayGain = 1.3f
        val entry =
            VorbisComment("replaygain_track_gain", replayGain.toString())
        applyReplayGain(ReplayGainType.TrackGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = 1f
    }

    @Test
    fun `Clamp min track gain`() {
        // Very negative replayGain values should approach minimum volume.
        val replayGain = -999f
        val entry =
            VorbisComment("replaygain_track_gain", replayGain.toString())
        applyReplayGain(ReplayGainType.TrackGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = 0f
    }

    @Test
    fun `Zero replay gain`() {
        // replayGain of 0 should be max volume.
        val replayGain = 0f
        val entry =
            VorbisComment("replaygain_track_gain", replayGain.toString())
        applyReplayGain(ReplayGainType.TrackGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = 1f
    }

    @Test
    fun `Invalid replayGain in tag`() {
        val replayGain = "foo"
        val entry =
            VorbisComment("replaygain_track_gain", replayGain)
        applyReplayGain(ReplayGainType.TrackGain, mockPlayer, Metadata(entry))
        verify(mockPlayer).volume = 1f
    }

    @Test
    fun `id3 multiple entries`() {
        val replayGain = -1.3f
        val entry1 =
            TextInformationFrame(
                "id",
                "foo",
                listOf<String>("bar")
            )
        val entry2 =
            TextInformationFrame(
                "id",
                "REPLAYGAIN_TRACK_GAIN",
                listOf<String>(replayGain.toString())
            )
        val entry3 =
            TextInformationFrame(
                "id",
                "bar",
                listOf<String>("foo")
            )
        applyReplayGain(
            ReplayGainType.TrackGain,
            mockPlayer,
            Metadata(entry1, entry2, entry3)
        )
        verify(mockPlayer).volume = expectedVolume(replayGain)
    }

    @Test
    fun `vorbisComment multiple entries`() {
        val replayGain = -1.3f
        val entry1 =
            VorbisComment("foo", "bar")
        val entry2 =
            VorbisComment("replaygain_track_gain", replayGain.toString())
        val entry3 =
            VorbisComment("bar", "foo")
        applyReplayGain(
            ReplayGainType.TrackGain,
            mockPlayer,
            Metadata(entry1, entry2, entry3)
        )
        verify(mockPlayer).volume = expectedVolume(replayGain)
    }

    @Test
    fun `duplicate replayGain tags`() {
        val replayGain1 = -1.3f
        val replayGain2 = -5.7f
        val entry1 =
            VorbisComment("replaygain_track_gain", replayGain1.toString())
        val entry2 =
            VorbisComment("replaygain_track_gain", replayGain2.toString())
        applyReplayGain(
            ReplayGainType.TrackGain,
            mockPlayer,
            Metadata(entry1, entry2)
        )
        verify(mockPlayer).volume = expectedVolume(replayGain2)
    }

    @Test
    fun `replayGainType no fallback`() {
        val trackGain = -1.3f
        val albumGain = -5.7f
        val entry1 =
            VorbisComment("replaygain_track_gain", trackGain.toString())
        val entry2 =
            VorbisComment("replaygain_album_gain", albumGain.toString())

        applyReplayGain(
            ReplayGainType.TrackGain,
            mockPlayer,
            Metadata(entry1, entry2)
        )
        verify(mockPlayer).volume = expectedVolume(trackGain)

        reset(mockPlayer)
        applyReplayGain(
            ReplayGainType.TrackGainWithFallback,
            mockPlayer,
            Metadata(entry1, entry2)
        )
        verify(mockPlayer).volume = expectedVolume(trackGain)

        reset(mockPlayer)
        applyReplayGain(
            ReplayGainType.AlbumGain,
            mockPlayer,
            Metadata(entry1, entry2)
        )
        verify(mockPlayer).volume = expectedVolume(albumGain)

        reset(mockPlayer)
        applyReplayGain(
            ReplayGainType.AlbumGainWithFallback,
            mockPlayer,
            Metadata(entry1, entry2)
        )
        verify(mockPlayer).volume = expectedVolume(albumGain)
    }

    @Test
    fun `replayGainType fallback`() {
        val trackGain = -1.3f
        val albumGain = -5.7f
        val trackEntry =
            VorbisComment("replaygain_track_gain", trackGain.toString())
        val albumEntry =
            VorbisComment("replaygain_album_gain", albumGain.toString())

        // Request track gain with fallback, but only album gain is available. Expect to get album gain.
        applyReplayGain(
            ReplayGainType.TrackGainWithFallback,
            mockPlayer,
            Metadata(albumEntry)
        )
        verify(mockPlayer).volume = expectedVolume(albumGain)

        // Request only track gain, but only album gain is available. Expect to get max volume.
        reset(mockPlayer)
        applyReplayGain(
            ReplayGainType.TrackGain,
            mockPlayer,
            Metadata(albumEntry)
        )
        verify(mockPlayer).volume = 1f

        // Request album gain with fallback, but only track gain is available. Expect to get track gain.
        reset(mockPlayer)
        applyReplayGain(
            ReplayGainType.AlbumGainWithFallback,
            mockPlayer,
            Metadata(trackEntry)
        )
        verify(mockPlayer).volume = expectedVolume(trackGain)

        // Request only album gain, but only track gain is available. Expect to get max volume.
        reset(mockPlayer)
        applyReplayGain(
            ReplayGainType.AlbumGain,
            mockPlayer,
            Metadata(trackEntry)
        )
        verify(mockPlayer).volume = 1f
    }
}
