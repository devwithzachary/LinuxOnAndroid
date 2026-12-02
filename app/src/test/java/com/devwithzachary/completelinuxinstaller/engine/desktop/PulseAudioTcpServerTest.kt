package com.devwithzachary.completelinuxinstaller.engine.desktop

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

class PulseAudioTcpServerTest {

    private class FakePcmAudioSink(val spec: PulseSampleSpec) : PcmAudioSink {
        val writtenChunks = CopyOnWriteArrayList<ByteArray>()
        @Volatile var playing = false
        @Volatile var paused = false
        @Volatile var flushed = false
        @Volatile var released = false
        @Volatile var currentVolume = 1f
        @Volatile var currentSampleRate = spec.rate

        override fun play() {
            playing = true
            paused = false
        }

        override fun pause() {
            paused = true
            playing = false
        }

        override fun flush() {
            flushed = true
        }

        override fun write(pcmBytes: ByteArray): Int {
            writtenChunks.add(pcmBytes.copyOf())
            return pcmBytes.size
        }

        override fun setVolume(gain: Float) {
            currentVolume = gain
        }

        override fun setSampleRate(rate: Int) {
            currentSampleRate = rate
        }

        override fun release() {
            released = true
        }
    }

    @Test
    fun testTagStructRoundTrip_allTypes() {
        val spec = PulseSampleSpec(PulseAudioProtocol.PA_SAMPLE_S16LE, 2, 48000)
        val map = PulseChannelMap.STEREO
        val cvol = PulseVolume(longArrayOf(0x10000L, 0x8000L))
        val tv = PulseTimeval(1234L, 567890L)
        val props = mapOf("application.name" to "pacat\u0000".toByteArray())

        val bytes = TagStructWriter()
            .putString("hello")
            .putString(null)
            .putU32(0x12345678L)
            .putU8(42)
            .putU64(0x1122334455667788L)
            .putS64(-99L)
            .putBoolean(true)
            .putBoolean(false)
            .putUsec(40_000L)
            .putTimeval(tv)
            .putArbitrary(byteArrayOf(1, 2, 3, 4))
            .putSampleSpec(spec)
            .putChannelMap(map)
            .putCVolume(cvol)
            .putVolume(0x10000L)
            .putProplist(props)
            .toByteArray()

        val reader = TagStructReader(bytes)
        assertEquals("hello", reader.readString())
        assertNull(reader.readString())
        assertEquals(0x12345678L, reader.readU32())
        assertEquals(42, reader.readU8())
        assertEquals(0x1122334455667788L, reader.readU64())
        assertEquals(-99L, reader.readS64())
        assertTrue(reader.readBoolean())
        assertFalse(reader.readBoolean())
        assertEquals(40_000L, reader.readUsec())
        assertEquals(tv, reader.readTimeval())
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), reader.readArbitrary())
        assertEquals(spec, reader.readSampleSpec())
        assertEquals(map, reader.readChannelMap())
        assertEquals(cvol, reader.readCVolume())
        assertEquals(0x10000L, reader.readVolume())
        val parsedProps = reader.readProplist()
        assertArrayEquals(props["application.name"], parsedProps["application.name"])
        assertFalse(reader.hasRemaining())
    }

    @Test
    fun testPcmConverter_formats() {
        val s16le = byteArrayOf(0x34, 0x12, 0x78, 0x56)
        assertArrayEquals(s16le, PulsePcmConverter.toAndroidPcm(s16le, PulseAudioProtocol.PA_SAMPLE_S16LE))

        val s16be = byteArrayOf(0x12, 0x34, 0x56, 0x78)
        assertArrayEquals(s16le, PulsePcmConverter.toAndroidPcm(s16be, PulseAudioProtocol.PA_SAMPLE_S16BE))

        val s32le = byteArrayOf(0x00, 0x01, 0x34, 0x12)
        assertArrayEquals(byteArrayOf(0x34, 0x12), PulsePcmConverter.toAndroidPcm(s32le, PulseAudioProtocol.PA_SAMPLE_S32LE))

        val s24le = byteArrayOf(0x01, 0x34, 0x12)
        assertArrayEquals(byteArrayOf(0x34, 0x12), PulsePcmConverter.toAndroidPcm(s24le, PulseAudioProtocol.PA_SAMPLE_S24LE))

        val s24_32le = byteArrayOf(0x01, 0x34, 0x12, 0x00)
        assertArrayEquals(byteArrayOf(0x34, 0x12), PulsePcmConverter.toAndroidPcm(s24_32le, PulseAudioProtocol.PA_SAMPLE_S24_32LE))
    }

    @Test
    fun testPulseAudioTcpServer_fullHandshakeAndPlaybackFlow() {
        val createdSinks = CopyOnWriteArrayList<FakePcmAudioSink>()
        val server = PulseAudioTcpServer(
            requestedPort = 0,
            sinkFactory = { spec ->
                FakePcmAudioSink(spec).also { createdSinks.add(it) }
            }
        )
        assertTrue(server.start())
        assertTrue(server.isRunning)
        val port = server.boundPort
        assertTrue(port > 0)

        try {
            Socket("127.0.0.1", port).use { sock ->
                sock.soTimeout = 3000
                val out = sock.getOutputStream()
                val input = sock.getInputStream()

                fun sendCmd(cmd: Int, tag: Long, block: TagStructWriter.() -> Unit = {}) {
                    val w = TagStructWriter().putU32(cmd).putU32(tag)
                    w.block()
                    PstreamFrame.writeFrame(
                        out,
                        PstreamFrame(PulseAudioProtocol.CONTROL_CHANNEL, 0L, 0L, w.toByteArray())
                    )
                }

                // 1. AUTH
                sendCmd(PulseAudioProtocol.PA_COMMAND_AUTH, 1L) {
                    putU32(16L)
                    putArbitrary(ByteArray(256))
                }
                val authReply = PstreamFrame.readFrame(input)!!
                val authReader = TagStructReader(authReply.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), authReader.readU32())
                assertEquals(1L, authReader.readU32())
                assertEquals(16L, authReader.readU32())

                // 2. SET_CLIENT_NAME
                sendCmd(PulseAudioProtocol.PA_COMMAND_SET_CLIENT_NAME, 2L) {
                    putProplist(mapOf("application.name" to "test\u0000".toByteArray()))
                }
                val nameReply = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), nameReply.readU32())
                assertEquals(2L, nameReply.readU32())
                assertTrue(nameReply.readU32() >= 1L)

                // 3. GET_SERVER_INFO & GET_SINK_INFO_LIST
                sendCmd(PulseAudioProtocol.PA_COMMAND_GET_SERVER_INFO, 3L)
                val serverInfo = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), serverInfo.readU32())
                assertEquals(3L, serverInfo.readU32())
                assertEquals("pulseaudio", serverInfo.readString())

                sendCmd(PulseAudioProtocol.PA_COMMAND_GET_SINK_INFO_LIST, 4L)
                val sinkList = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), sinkList.readU32())
                assertEquals(4L, sinkList.readU32())
                assertEquals(0L, sinkList.readU32())
                assertEquals("loa_sink", sinkList.readString())

                // 4. CREATE_PLAYBACK_STREAM
                val spec = PulseSampleSpec(PulseAudioProtocol.PA_SAMPLE_S16LE, 2, 44100)
                sendCmd(PulseAudioProtocol.PA_COMMAND_CREATE_PLAYBACK_STREAM, 5L) {
                    putSampleSpec(spec)
                    putChannelMap(PulseChannelMap.STEREO)
                    putU32(PulseAudioProtocol.PA_INVALID_INDEX)
                    putString(null)
                    putU32(PulseAudioProtocol.PA_INVALID_INDEX)
                    putBoolean(false)
                    putU32(PulseAudioProtocol.PA_INVALID_INDEX)
                    putU32(PulseAudioProtocol.PA_INVALID_INDEX)
                    putU32(PulseAudioProtocol.PA_INVALID_INDEX)
                    putU32(0L)
                    putCVolume(PulseVolume.stereoNorm())
                }
                val createReply = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), createReply.readU32())
                assertEquals(5L, createReply.readU32())
                val channelId = createReply.readU32()
                assertTrue(channelId >= 1L)

                // PA_COMMAND_STARTED follows uncorked stream creation
                val started = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_STARTED.toLong(), started.readU32())
                started.readU32()
                assertEquals(channelId, started.readU32())

                val sink = createdSinks.firstOrNull()
                assertNotNull(sink)
                assertTrue(sink!!.playing)

                // 5. Send PCM data frame and verify PA_COMMAND_REQUEST
                val pcm = byteArrayOf(0x10, 0x20, 0x30, 0x40, 0x50, 0x60, 0x70, 0x01)
                PstreamFrame.writeFrame(out, PstreamFrame(channelId, 0L, 0L, pcm))
                val reqFrame = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REQUEST.toLong(), reqFrame.readU32())
                reqFrame.readU32()
                assertEquals(channelId, reqFrame.readU32())
                assertEquals(pcm.size.toLong(), reqFrame.readU32())
                assertEquals(1, sink.writtenChunks.size)
                assertArrayEquals(pcm, sink.writtenChunks[0])

                // 6. Mute / unmute & Cork / Drain / Delete
                server.setMuted(true)
                assertEquals(0f, sink.currentVolume, 0.001f)
                server.setMuted(false)
                assertEquals(1f, sink.currentVolume, 0.001f)

                sendCmd(PulseAudioProtocol.PA_COMMAND_CORK_PLAYBACK_STREAM, 6L) {
                    putU32(channelId)
                    putBoolean(true)
                }
                val corkReply = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), corkReply.readU32())
                assertTrue(sink.paused)

                sendCmd(PulseAudioProtocol.PA_COMMAND_DRAIN_PLAYBACK_STREAM, 7L) {
                    putU32(channelId)
                }
                val drainReply = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), drainReply.readU32())

                sendCmd(PulseAudioProtocol.PA_COMMAND_DELETE_PLAYBACK_STREAM, 8L) {
                    putU32(channelId)
                }
                val deleteReply = TagStructReader(PstreamFrame.readFrame(input)!!.payload)
                assertEquals(PulseAudioProtocol.PA_COMMAND_REPLY.toLong(), deleteReply.readU32())
                assertTrue(sink.released)
            }
        } finally {
            server.stop()
            assertFalse(server.isRunning)
        }
    }
}
