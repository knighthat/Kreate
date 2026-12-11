/*
 * Kreate
 * Copyright (C) 2026 KnightHat
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

@file:OptIn(UnstableApi::class)

package me.knighthat.kreate3.playback

import android.content.Context
import android.net.Uri
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.TimestampAdjuster
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaChunkExtractor
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractor
import androidx.media3.extractor.ForwardingExtractorOutput
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.TrackOutput

/**
 * Decoded songs go through [processor], which changes their loudness. The renderer tells it
 * which song every buffer comes from: the song's id rides on its audio [Format]
 * ([Format.customData], put there by [SongSources]), and the format that comes with a buffer is
 * the one of the song it was decoded from, however far the decoder is ahead of the speakers.
 */
internal class LoudnessRenderersFactory(
    context: Context,
    private val processor: LoudnessGainProcessor,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setEnableFloatOutput(enableFloatOutput)
        .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
        .setAudioProcessors(arrayOf(processor))
        .build()

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        out.add(
            SongAudioRenderer(
                context, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener,
                audioSink, processor
            )
        )
    }
}

private class SongAudioRenderer(
    context: Context,
    selector: MediaCodecSelector,
    enableDecoderFallback: Boolean,
    eventHandler: Handler,
    eventListener: AudioRendererEventListener,
    sink: AudioSink,
    private val processor: LoudnessGainProcessor,
) : MediaCodecAudioRenderer(
    context,
    MediaCodecAdapter.Factory.getDefault(context),
    selector,
    enableDecoderFallback,
    eventHandler,
    eventListener,
    sink,
) {

    override fun processOutputBuffer(
        positionUs: Long,
        elapsedRealtimeUs: Long,
        codec: MediaCodecAdapter?,
        buffer: java.nio.ByteBuffer?,
        bufferIndex: Int,
        bufferFlags: Int,
        sampleCount: Int,
        bufferPresentationTimeUs: Long,
        isDecodeOnlyBuffer: Boolean,
        isLastBuffer: Boolean,
        format: Format,
    ): Boolean {
        processor.songId = format.customData as? String
        return super.processOutputBuffer(
            positionUs, elapsedRealtimeUs, codec, buffer, bufferIndex, bufferFlags, sampleCount,
            bufferPresentationTimeUs, isDecodeOnlyBuffer, isLastBuffer, format
        )
    }
}

/**
 * Songs as `ProgressiveMediaSource`s, whose audio formats carry the id of their song, see
 * [LoudnessRenderersFactory]. A source is made for each song, with the song's id in its extractors.
 * A song [converted] by the server is an `HlsMediaSource` of the same kind, the playlist is the
 * item's address.
 *
 * @param converted the address of the playlist the item is read from, `null` for an item that is
 * read as one file
 */
internal class SongSources(
    private val data: DataSource.Factory,
    private val checkIntervalBytes: Int,
    private val errorPolicy: LoadErrorHandlingPolicy,
    private val converted: (MediaItem) -> HlsAddress? = { null },
) : MediaSource.Factory {

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        converted(mediaItem)?.let { return convertedSource(mediaItem, it) }
        return fileSource(mediaItem)
    }

    private fun convertedSource(mediaItem: MediaItem, playlist: HlsAddress): MediaSource =
        HlsMediaSource.Factory(data)
            .setExtractorFactory(SongTaggingHlsExtractors(mediaItem.mediaId))
            .setLoadErrorHandlingPolicy(errorPolicy)
            .createMediaSource(
                mediaItem.buildUpon()
                    .setUri(playlist.uri.toString())
                    .setMimeType(MimeTypes.APPLICATION_M3U8)
                    .build()
            )

    private fun fileSource(mediaItem: MediaItem): MediaSource =
        ProgressiveMediaSource.Factory(
            data,
            SongTaggingExtractors(DefaultExtractorsFactory(), mediaItem.mediaId)
        )
            .setContinueLoadingCheckIntervalBytes(checkIntervalBytes)
            .setLoadErrorHandlingPolicy(errorPolicy)
            .createMediaSource(mediaItem)

    // Fixed, a source is made with what the constructor was given
    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory =
        this

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory =
        this

    override fun getSupportedTypes(): IntArray =
        intArrayOf(C.CONTENT_TYPE_OTHER, C.CONTENT_TYPE_HLS)
}

/** The extractors of segments, whose audio formats carry the id of their song. */
private class SongTaggingHlsExtractors(
    private val songId: String,
    private val extractors: HlsExtractorFactory = DefaultHlsExtractorFactory(),
) : HlsExtractorFactory by extractors {

    override fun createExtractor(
        uri: Uri,
        format: Format,
        muxedCaptionFormats: List<Format>?,
        timestampAdjuster: TimestampAdjuster,
        responseHeaders: Map<String, List<String>>,
        sniffingExtractorInput: ExtractorInput,
        playerId: PlayerId,
    ): HlsMediaChunkExtractor = SongTaggingChunkExtractor(
        extractors.createExtractor(
            uri, format, muxedCaptionFormats, timestampAdjuster, responseHeaders,
            sniffingExtractorInput, playerId
        ),
        songId,
    )
}

private class SongTaggingChunkExtractor(
    private val extractor: HlsMediaChunkExtractor,
    private val songId: String,
) : HlsMediaChunkExtractor by extractor {

    override fun init(output: ExtractorOutput) =
        extractor.init(object : ForwardingExtractorOutput(output) {
            override fun track(id: Int, type: Int): TrackOutput {
                val track = super.track(id, type)
                return if (type == C.TRACK_TYPE_AUDIO) SongTaggingTrack(track, songId) else track
            }
        })

    override fun recreate(): HlsMediaChunkExtractor =
        SongTaggingChunkExtractor(extractor.recreate(), songId)
}

private class SongTaggingExtractors(
    private val extractors: ExtractorsFactory,
    private val songId: String,
) : ExtractorsFactory {

    override fun createExtractors(): Array<Extractor> = extractors.createExtractors()
        .map<Extractor, Extractor> { SongTaggingExtractor(it, songId) }
        .toTypedArray()

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>,
    ): Array<Extractor> = extractors.createExtractors(uri, responseHeaders)
        .map<Extractor, Extractor> { SongTaggingExtractor(it, songId) }
        .toTypedArray()
}

private class SongTaggingExtractor(
    extractor: Extractor,
    private val songId: String,
) : ForwardingExtractor(extractor) {

    override fun init(output: ExtractorOutput) =
        super.init(object : ForwardingExtractorOutput(output) {
            override fun track(id: Int, type: Int): TrackOutput {
                val track = super.track(id, type)
                return if (type == C.TRACK_TYPE_AUDIO) SongTaggingTrack(track, songId) else track
            }
        })
}

private class SongTaggingTrack(
    track: TrackOutput,
    private val songId: String,
) : ForwardingTrackOutput(track) {

    override fun format(format: Format) =
        super.format(format.buildUpon().setCustomData(songId).build())
}
