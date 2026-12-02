package com.devwithzachary.completelinuxinstaller.engine.desktop

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

interface PcmAudioSink {
    fun play()
    fun pause()
    fun flush()
    fun write(pcmBytes: ByteArray): Int
    fun setVolume(gain: Float)
    fun setSampleRate(rate: Int)
    fun release()
}

fun interface PcmAudioSinkFactory {
    fun createSink(sampleSpec: PulseSampleSpec): PcmAudioSink
}

class AndroidAudioTrackSinkFactory : PcmAudioSinkFactory {
    override fun createSink(sampleSpec: PulseSampleSpec): PcmAudioSink {
        val safeRate = sampleSpec.rate.coerceIn(8000, 192000)
        val channels = if (sampleSpec.channels <= 1) 1 else 2
        val channelMask = if (channels == 1) {
            AudioFormat.CHANNEL_OUT_MONO
        } else {
            AudioFormat.CHANNEL_OUT_STEREO
        }
        val encoding = when (sampleSpec.format) {
            PulseAudioProtocol.PA_SAMPLE_U8 -> AudioFormat.ENCODING_PCM_8BIT
            PulseAudioProtocol.PA_SAMPLE_FLOAT32LE,
            PulseAudioProtocol.PA_SAMPLE_FLOAT32BE -> AudioFormat.ENCODING_PCM_FLOAT
            else -> AudioFormat.ENCODING_PCM_16BIT
        }
        val minBuf = AudioTrack.getMinBufferSize(safeRate, channelMask, encoding).coerceAtLeast(4096)
        val frameBytes = (if (encoding == AudioFormat.ENCODING_PCM_8BIT) 1 else if (encoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2) * channels
        val bufSize = maxOf(minBuf * 2, frameBytes * 2048)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(safeRate)
                    .setChannelMask(channelMask)
                    .setEncoding(encoding)
                    .build()
            )
            .setBufferSizeInBytes(bufSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setSessionId(AudioManager.AUDIO_SESSION_ID_GENERATE)
            .build()

        return object : PcmAudioSink {
            override fun play() {
                runCatching {
                    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        track.play()
                    }
                }
            }

            override fun pause() {
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                }
            }

            override fun flush() {
                runCatching {
                    track.pause()
                    track.flush()
                }
            }

            override fun write(pcmBytes: ByteArray): Int {
                if (pcmBytes.isEmpty()) return 0
                return try {
                    track.write(pcmBytes, 0, pcmBytes.size, AudioTrack.WRITE_BLOCKING)
                } catch (_: Throwable) {
                    0
                }
            }

            override fun setVolume(gain: Float) {
                runCatching {
                    track.setVolume(gain.coerceIn(0f, 1f))
                }
            }

            override fun setSampleRate(rate: Int) {
                runCatching {
                    track.playbackRate = rate.coerceIn(8000, 192000)
                }
            }

            override fun release() {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
            }
        }
    }
}

class PulseAudioTcpServer(
    val requestedPort: Int = PulseAudioProtocol.DEFAULT_PORT,
    private val sinkFactory: PcmAudioSinkFactory = AndroidAudioTrackSinkFactory()
) {
    companion object {
        private const val TAG = "PulseAudioTcpServer"
        private const val DEFAULT_LATENCY_USEC = 40_000L
        private const val SINK_NAME = "loa_sink"
        private const val SINK_DESC = "LinuxOnAndroid Audio"
        private const val MONITOR_NAME = "loa_sink.monitor"
    }

    private data class PlaybackStream(
        val channelId: Long,
        val sinkInputIndex: Long,
        val sampleSpec: PulseSampleSpec,
        val channelMap: PulseChannelMap,
        val sink: PcmAudioSink,
        @Volatile var tlength: Long,
        @Volatile var maxlength: Long,
        @Volatile var prebuf: Long,
        @Volatile var minreq: Long,
        @Volatile var corked: Boolean,
        @Volatile var muted: Boolean,
        @Volatile var gain: Float,
        @Volatile var bytesReceived: Long = 0L,
        @Volatile var bytesPlayed: Long = 0L
    )

    @Volatile
    private var running = false

    @Volatile
    private var globalMuted = false

    @Volatile
    private var serverSocket: ServerSocket? = null

    private var acceptThread: Thread? = null
    private val clientCounter = AtomicInteger(0)
    private val streamCounter = AtomicInteger(1)
    private val activeSockets = CopyOnWriteArrayList<Socket>()
    private val allStreams = ConcurrentHashMap<Long, PlaybackStream>()

    val isRunning: Boolean
        get() = running

    val boundPort: Int
        get() = serverSocket?.localPort ?: requestedPort

    @Synchronized
    fun start(): Boolean {
        if (running) return true
        return try {
            val socket = ServerSocket(requestedPort, 16, InetAddress.getByName("127.0.0.1")).apply {
                reuseAddress = true
            }
            serverSocket = socket
            running = true
            val thread = Thread({
                acceptLoop(socket)
            }, "LOA-PulseAudio-Accept").apply {
                isDaemon = true
            }
            acceptThread = thread
            thread.start()
            runCatching { Log.i(TAG, "Started PulseAudio TCP server on 127.0.0.1:${socket.localPort}") }
            true
        } catch (t: Throwable) {
            runCatching { Log.e(TAG, "Failed to start PulseAudio TCP server on port $requestedPort", t) }
            running = false
            runCatching { serverSocket?.close() }
            serverSocket = null
            false
        }
    }

    @Synchronized
    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null

        for (sock in activeSockets) {
            runCatching { sock.close() }
        }
        activeSockets.clear()

        for ((_, stream) in allStreams) {
            stream.sink.release()
        }
        allStreams.clear()
        runCatching { Log.i(TAG, "Stopped PulseAudio TCP server") }
    }

    fun setMuted(muted: Boolean) {
        globalMuted = muted
        for ((_, stream) in allStreams) {
            stream.sink.setVolume(if (globalMuted || stream.muted) 0f else stream.gain)
        }
    }

    private fun acceptLoop(server: ServerSocket) {
        while (running && !server.isClosed) {
            val client = try {
                server.accept()
            } catch (_: Throwable) {
                break
            }
            val clientId = clientCounter.incrementAndGet()
            activeSockets.add(client)
            Thread({
                handleClient(client, clientId)
            }, "LOA-PulseAudio-Client-$clientId").apply {
                isDaemon = true
                start()
            }
        }
    }

    private fun handleClient(socket: Socket, clientId: Int) {
        val clientStreams = ConcurrentHashMap<Long, PlaybackStream>()
        val writeLock = Any()
        try {
            socket.tcpNoDelay = true
            val input = socket.getInputStream()
            val output = socket.getOutputStream()

            while (running && !socket.isClosed) {
                val frame = PstreamFrame.readFrame(input) ?: break
                if (frame.channel == PulseAudioProtocol.CONTROL_CHANNEL) {
                    handleControlFrame(
                        payload = frame.payload,
                        output = output,
                        writeLock = writeLock,
                        clientId = clientId,
                        clientStreams = clientStreams
                    )
                } else {
                    handleAudioDataFrame(
                        channelId = frame.channel,
                        pcmPayload = frame.payload,
                        output = output,
                        writeLock = writeLock,
                        clientStreams = clientStreams
                    )
                }
            }
        } catch (_: EOFException) {
            // Normal client disconnect
        } catch (t: Throwable) {
            if (running) {
                runCatching { Log.d(TAG, "PulseAudio client #$clientId closed: ${t.message}") }
            }
        } finally {
            activeSockets.remove(socket)
            runCatching { socket.close() }
            for ((id, stream) in clientStreams) {
                allStreams.remove(id)
                stream.sink.release()
            }
            clientStreams.clear()
        }
    }

    private fun handleAudioDataFrame(
        channelId: Long,
        pcmPayload: ByteArray,
        output: OutputStream,
        writeLock: Any,
        clientStreams: ConcurrentHashMap<Long, PlaybackStream>
    ) {
        val stream = clientStreams[channelId] ?: return
        if (pcmPayload.isEmpty()) return

        val pcmForAndroid = PulsePcmConverter.toAndroidPcm(pcmPayload, stream.sampleSpec.format)
        if (!stream.corked) {
            stream.sink.play()
        }
        stream.sink.write(pcmForAndroid)
        stream.bytesReceived += pcmPayload.size
        stream.bytesPlayed += pcmPayload.size

        // Request next chunk of audio data from the client
        sendCommand(
            output = output,
            writeLock = writeLock,
            command = PulseAudioProtocol.PA_COMMAND_REQUEST,
            tag = 0L
        ) {
            putU32(channelId)
            putU32(pcmPayload.size.toLong())
        }
    }

    private fun handleControlFrame(
        payload: ByteArray,
        output: OutputStream,
        writeLock: Any,
        clientId: Int,
        clientStreams: ConcurrentHashMap<Long, PlaybackStream>
    ) {
        val reader = TagStructReader(payload)
        val command = reader.readU32().toInt()
        val tag = reader.readU32()

        when (command) {
            PulseAudioProtocol.PA_COMMAND_AUTH -> {
                if (reader.hasRemaining()) reader.readU32() // client version/flags
                if (reader.hasRemaining()) reader.readArbitrary() // auth cookie
                sendReply(output, writeLock, tag) {
                    putU32(PulseAudioProtocol.PROTOCOL_VERSION)
                }
            }

            PulseAudioProtocol.PA_COMMAND_SET_CLIENT_NAME -> {
                if (reader.hasRemaining()) reader.readProplist()
                sendReply(output, writeLock, tag) {
                    putU32(clientId)
                }
            }

            PulseAudioProtocol.PA_COMMAND_GET_SERVER_INFO -> {
                val defaultSpec = PulseSampleSpec(PulseAudioProtocol.PA_SAMPLE_S16LE, 2, 44100)
                sendReply(output, writeLock, tag) {
                    putString("pulseaudio")
                    putString("16.1-LinuxOnAndroid")
                    putString("android")
                    putString("android")
                    putSampleSpec(defaultSpec)
                    putString(SINK_NAME)
                    putString(MONITOR_NAME)
                    putU32(0x4C4F4100L)
                    putChannelMap(PulseChannelMap.STEREO)
                }
            }

            PulseAudioProtocol.PA_COMMAND_LOOKUP_SINK -> {
                if (reader.hasRemaining()) reader.readString()
                sendReply(output, writeLock, tag) {
                    putU32(0L)
                }
            }

            PulseAudioProtocol.PA_COMMAND_LOOKUP_SOURCE -> {
                if (reader.hasRemaining()) reader.readString()
                sendReply(output, writeLock, tag) {
                    putU32(0L)
                }
            }

            PulseAudioProtocol.PA_COMMAND_GET_SINK_INFO,
            PulseAudioProtocol.PA_COMMAND_GET_SINK_INFO_LIST -> {
                sendReply(output, writeLock, tag) {
                    writeDefaultSinkInfo(this)
                }
            }

            PulseAudioProtocol.PA_COMMAND_CREATE_PLAYBACK_STREAM -> {
                handleCreatePlaybackStream(reader, tag, output, writeLock, clientStreams)
            }

            PulseAudioProtocol.PA_COMMAND_DELETE_PLAYBACK_STREAM -> {
                val channelId = if (reader.hasRemaining()) reader.readU32() else -1L
                val stream = clientStreams.remove(channelId)
                if (stream != null) {
                    allStreams.remove(channelId)
                    stream.sink.release()
                }
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_DRAIN_PLAYBACK_STREAM -> {
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_CORK_PLAYBACK_STREAM -> {
                val channelId = reader.readU32()
                val corked = reader.readBoolean()
                val stream = clientStreams[channelId]
                if (stream != null) {
                    stream.corked = corked
                    if (corked) {
                        stream.sink.pause()
                    } else {
                        stream.sink.play()
                    }
                }
                sendReply(output, writeLock, tag) {}
                if (stream != null && !corked) {
                    sendCommand(output, writeLock, PulseAudioProtocol.PA_COMMAND_STARTED, 0L) {
                        putU32(channelId)
                    }
                    sendCommand(output, writeLock, PulseAudioProtocol.PA_COMMAND_REQUEST, 0L) {
                        putU32(channelId)
                        putU32(stream.tlength)
                    }
                }
            }

            PulseAudioProtocol.PA_COMMAND_FLUSH_PLAYBACK_STREAM -> {
                val channelId = reader.readU32()
                val stream = clientStreams[channelId]
                stream?.sink?.flush()
                sendReply(output, writeLock, tag) {}
                if (stream != null) {
                    sendCommand(output, writeLock, PulseAudioProtocol.PA_COMMAND_REQUEST, 0L) {
                        putU32(channelId)
                        putU32(stream.tlength)
                    }
                }
            }

            PulseAudioProtocol.PA_COMMAND_TRIGGER_PLAYBACK_STREAM,
            PulseAudioProtocol.PA_COMMAND_PREBUF_PLAYBACK_STREAM -> {
                val channelId = if (reader.hasRemaining()) reader.readU32() else -1L
                val stream = clientStreams[channelId]
                if (stream != null && !stream.corked) {
                    stream.sink.play()
                }
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_GET_PLAYBACK_LATENCY -> {
                val channelId = reader.readU32()
                val clientNow = if (reader.hasRemaining()) reader.readTimeval() else PulseTimeval(0L, 0L)
                val nowMs = System.currentTimeMillis()
                val nowTv = PulseTimeval(nowMs / 1000L, (nowMs % 1000L) * 1000L)
                val stream = clientStreams[channelId]
                val received = stream?.bytesReceived ?: 0L
                val played = stream?.bytesPlayed ?: 0L
                val playing = stream != null && !stream.corked
                sendReply(output, writeLock, tag) {
                    putUsec(DEFAULT_LATENCY_USEC)
                    putUsec(0L)
                    putBoolean(playing)
                    putTimeval(clientNow)
                    putTimeval(nowTv)
                    putS64(received)
                    putS64(played)
                    putU64(0L)
                    putU64(played)
                }
            }

            PulseAudioProtocol.PA_COMMAND_SET_PLAYBACK_STREAM_BUFFER_ATTR -> {
                val channelId = reader.readU32()
                val reqMax = reader.readU32()
                val reqTlen = reader.readU32()
                val reqPrebuf = reader.readU32()
                val reqMinreq = reader.readU32()
                val stream = clientStreams[channelId]
                val spec = stream?.sampleSpec ?: PulseSampleSpec(PulseAudioProtocol.PA_SAMPLE_S16LE, 2, 44100)
                val (maxlength, tlength, prebuf, minreq) = normalizeBufferAttrs(spec, reqMax, reqTlen, reqPrebuf, reqMinreq)
                if (stream != null) {
                    stream.maxlength = maxlength
                    stream.tlength = tlength
                    stream.prebuf = prebuf
                    stream.minreq = minreq
                }
                sendReply(output, writeLock, tag) {
                    putU32(maxlength)
                    putU32(tlength)
                    putU32(prebuf)
                    putU32(minreq)
                    putUsec(DEFAULT_LATENCY_USEC)
                }
            }

            PulseAudioProtocol.PA_COMMAND_UPDATE_PLAYBACK_STREAM_SAMPLE_RATE -> {
                val channelId = reader.readU32()
                val rate = reader.readU32().toInt()
                clientStreams[channelId]?.sink?.setSampleRate(rate)
                sendReply(output, writeLock, tag) {
                    putU32(rate)
                }
            }

            PulseAudioProtocol.PA_COMMAND_SET_SINK_INPUT_VOLUME -> {
                val index = reader.readU32()
                val vol = reader.readCVolume()
                val gain = vol.averageGainFloat()
                for ((_, s) in clientStreams) {
                    if (s.sinkInputIndex == index) {
                        s.gain = gain
                        s.sink.setVolume(if (globalMuted || s.muted) 0f else s.gain)
                    }
                }
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_SET_SINK_VOLUME -> {
                if (reader.hasRemaining()) reader.readU32()
                if (reader.hasRemaining()) reader.readString()
                if (reader.hasRemaining()) {
                    val vol = reader.readCVolume()
                    val gain = vol.averageGainFloat()
                    for ((_, s) in allStreams) {
                        s.gain = gain
                        s.sink.setVolume(if (globalMuted || s.muted) 0f else s.gain)
                    }
                }
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_SET_SINK_MUTE -> {
                if (reader.hasRemaining()) reader.readU32()
                if (reader.hasRemaining()) reader.readString()
                if (reader.hasRemaining()) {
                    setMuted(reader.readBoolean())
                }
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_SET_SINK_INPUT_MUTE -> {
                val index = reader.readU32()
                val muted = reader.readBoolean()
                for ((_, s) in clientStreams) {
                    if (s.sinkInputIndex == index) {
                        s.muted = muted
                        s.sink.setVolume(if (globalMuted || s.muted) 0f else s.gain)
                    }
                }
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_STAT -> {
                sendReply(output, writeLock, tag) {
                    putU32(0L)
                    putU32(0L)
                    putU32(0L)
                    putU32(0L)
                    putU32(0L)
                }
            }

            PulseAudioProtocol.PA_COMMAND_EXIT -> {
                sendReply(output, writeLock, tag) {}
            }

            PulseAudioProtocol.PA_COMMAND_GET_SOURCE_INFO_LIST,
            PulseAudioProtocol.PA_COMMAND_GET_SINK_INPUT_INFO_LIST,
            PulseAudioProtocol.PA_COMMAND_GET_MODULE_INFO_LIST,
            PulseAudioProtocol.PA_COMMAND_GET_CLIENT_INFO_LIST,
            PulseAudioProtocol.PA_COMMAND_SUBSCRIBE,
            PulseAudioProtocol.PA_COMMAND_SET_DEFAULT_SINK,
            PulseAudioProtocol.PA_COMMAND_SET_PLAYBACK_STREAM_NAME,
            PulseAudioProtocol.PA_COMMAND_UPDATE_PLAYBACK_STREAM_PROPLIST,
            PulseAudioProtocol.PA_COMMAND_UPDATE_CLIENT_PROPLIST,
            PulseAudioProtocol.PA_COMMAND_REMOVE_PLAYBACK_STREAM_PROPLIST,
            PulseAudioProtocol.PA_COMMAND_REMOVE_CLIENT_PROPLIST -> {
                sendReply(output, writeLock, tag) {}
            }

            else -> {
                sendError(output, writeLock, tag, PulseAudioProtocol.PA_ERR_NOTIMPLEMENTED)
            }
        }
    }

    private fun handleCreatePlaybackStream(
        reader: TagStructReader,
        tag: Long,
        output: OutputStream,
        writeLock: Any,
        clientStreams: ConcurrentHashMap<Long, PlaybackStream>
    ) {
        val sampleSpec = reader.readSampleSpec()
        val channelMap = reader.readChannelMap()
        if (reader.hasRemaining()) reader.readU32() // sink index
        if (reader.hasRemaining()) reader.readString() // sink name
        val reqMaxlength = if (reader.hasRemaining()) reader.readU32() else PulseAudioProtocol.PA_INVALID_INDEX
        val corked = if (reader.hasRemaining()) reader.readBoolean() else false
        val reqTlength = if (reader.hasRemaining()) reader.readU32() else PulseAudioProtocol.PA_INVALID_INDEX
        val reqPrebuf = if (reader.hasRemaining()) reader.readU32() else PulseAudioProtocol.PA_INVALID_INDEX
        val reqMinreq = if (reader.hasRemaining()) reader.readU32() else PulseAudioProtocol.PA_INVALID_INDEX
        if (reader.hasRemaining()) reader.readU32() // sync id
        val cvolume = if (reader.hasRemaining()) reader.readCVolume() else PulseVolume.stereoNorm()

        // Drain remaining optional v12..v16 fields safely
        var muted = false
        try {
            if (reader.hasRemaining()) reader.readBoolean() // no_remap
            if (reader.hasRemaining()) reader.readBoolean() // no_remix
            if (reader.hasRemaining()) reader.readBoolean() // fix_format
            if (reader.hasRemaining()) reader.readBoolean() // fix_rate
            if (reader.hasRemaining()) reader.readBoolean() // fix_channels
            if (reader.hasRemaining()) reader.readBoolean() // no_move
            if (reader.hasRemaining()) reader.readBoolean() // variable_rate
            if (reader.hasRemaining()) muted = reader.readBoolean() // muted
            if (reader.hasRemaining()) reader.readBoolean() // adjust_latency
            if (reader.hasRemaining()) reader.readProplist() // proplist
        } catch (_: Throwable) {
            // Optional tail fields vary across client versions
        }

        val (maxlength, tlength, prebuf, minreq) = normalizeBufferAttrs(
            sampleSpec,
            reqMaxlength,
            reqTlength,
            reqPrebuf,
            reqMinreq
        )
        val channelId = streamCounter.getAndIncrement().toLong()
        val sinkInputIndex = channelId
        val gain = cvolume.averageGainFloat()
        val sink = sinkFactory.createSink(sampleSpec)
        sink.setVolume(if (globalMuted || muted) 0f else gain)
        if (!corked) {
            sink.play()
        }

        val stream = PlaybackStream(
            channelId = channelId,
            sinkInputIndex = sinkInputIndex,
            sampleSpec = sampleSpec,
            channelMap = channelMap,
            sink = sink,
            tlength = tlength,
            maxlength = maxlength,
            prebuf = prebuf,
            minreq = minreq,
            corked = corked,
            muted = muted,
            gain = gain
        )
        clientStreams[channelId] = stream
        allStreams[channelId] = stream

        sendReply(output, writeLock, tag) {
            putU32(channelId)
            putU32(sinkInputIndex)
            putU32(tlength) // initial requested missing bytes
            putU32(maxlength)
            putU32(tlength)
            putU32(prebuf)
            putU32(minreq)
            putSampleSpec(sampleSpec)
            putChannelMap(channelMap)
            putU32(0L)
            putString(SINK_NAME)
            putBoolean(false)
            putUsec(DEFAULT_LATENCY_USEC)
        }

        if (!corked) {
            sendCommand(output, writeLock, PulseAudioProtocol.PA_COMMAND_STARTED, 0L) {
                putU32(channelId)
            }
        }
    }

    private fun writeDefaultSinkInfo(writer: TagStructWriter) {
        val spec = PulseSampleSpec(PulseAudioProtocol.PA_SAMPLE_S16LE, 2, 44100)
        writer.putU32(0L)
        writer.putString(SINK_NAME)
        writer.putString(SINK_DESC)
        writer.putSampleSpec(spec)
        writer.putChannelMap(PulseChannelMap.STEREO)
        writer.putU32(0L) // owner_module
        writer.putCVolume(PulseVolume.stereoNorm())
        writer.putBoolean(globalMuted)
        writer.putU32(0L) // monitor_source
        writer.putString(MONITOR_NAME)
        writer.putUsec(DEFAULT_LATENCY_USEC)
        writer.putString("android-audiotrack")
        writer.putU32(0L) // flags
        writer.putProplist(emptyMap())
        writer.putUsec(DEFAULT_LATENCY_USEC)
        writer.putVolume(PulseAudioProtocol.PA_VOLUME_NORM)
        writer.putU32(0L) // PA_SINK_RUNNING
        writer.putU32(65537L) // n_volume_steps
        writer.putU32(PulseAudioProtocol.PA_INVALID_INDEX) // card
        writer.putU32(0L) // n_ports
        writer.putString(null) // active_port
    }

    private data class NormalizedBufferAttrs(
        val maxlength: Long,
        val tlength: Long,
        val prebuf: Long,
        val minreq: Long
    )

    private fun normalizeBufferAttrs(
        spec: PulseSampleSpec,
        reqMax: Long,
        reqTlen: Long,
        reqPrebuf: Long,
        reqMinreq: Long
    ): NormalizedBufferAttrs {
        val frameSize = spec.frameSize().coerceAtLeast(1)
        val defaultTlen = ((spec.bytesPerSecond() / 10) / frameSize * frameSize).coerceAtLeast(16384)
        val tlength = if (reqTlen == PulseAudioProtocol.PA_INVALID_INDEX || reqTlen <= 0L) {
            defaultTlen.toLong()
        } else {
            reqTlen.coerceIn(4096L, 262144L)
        }
        val maxlength = if (reqMax == PulseAudioProtocol.PA_INVALID_INDEX || reqMax <= 0L) {
            maxOf(tlength * 2L, 65536L)
        } else {
            maxOf(reqMax, tlength)
        }
        val minreq = if (reqMinreq == PulseAudioProtocol.PA_INVALID_INDEX || reqMinreq <= 0L) {
            maxOf(tlength / 4L, 4096L)
        } else {
            reqMinreq.coerceAtMost(tlength)
        }
        val prebuf = if (reqPrebuf == PulseAudioProtocol.PA_INVALID_INDEX) {
            minOf(tlength, 8192L)
        } else {
            reqPrebuf.coerceAtMost(tlength)
        }
        return NormalizedBufferAttrs(maxlength = maxlength, tlength = tlength, prebuf = prebuf, minreq = minreq)
    }

    private inline fun sendReply(
        output: OutputStream,
        writeLock: Any,
        tag: Long,
        block: TagStructWriter.() -> Unit
    ) {
        sendCommand(output, writeLock, PulseAudioProtocol.PA_COMMAND_REPLY, tag, block)
    }

    private fun sendError(output: OutputStream, writeLock: Any, tag: Long, errorCode: Int) {
        sendCommand(output, writeLock, PulseAudioProtocol.PA_COMMAND_ERROR, tag) {
            putU32(errorCode)
        }
    }

    private inline fun sendCommand(
        output: OutputStream,
        writeLock: Any,
        command: Int,
        tag: Long,
        block: TagStructWriter.() -> Unit
    ) {
        val writer = TagStructWriter()
        writer.putU32(command)
        writer.putU32(tag)
        writer.block()
        val payload = writer.toByteArray()
        val frame = PstreamFrame(
            channel = PulseAudioProtocol.CONTROL_CHANNEL,
            offset = 0L,
            flags = 0L,
            payload = payload
        )
        synchronized(writeLock) {
            PstreamFrame.writeFrame(output, frame)
        }
    }
}
