package com.devwithzachary.completelinuxinstaller.engine.desktop

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

object PulseAudioProtocol {
    const val PROTOCOL_VERSION = 16
    const val DEFAULT_PORT = 4713
    const val CONTROL_CHANNEL = 0xFFFFFFFFL
    const val FRAME_HEADER_SIZE = 20
    const val PA_VOLUME_NORM = 0x10000L
    const val PA_INVALID_INDEX = 0xFFFFFFFFL
    const val MAX_FRAME_BYTES = 4 * 1024 * 1024

    // Command IDs (pulsecore/native-common.h)
    const val PA_COMMAND_ERROR = 0
    const val PA_COMMAND_TIMEOUT = 1
    const val PA_COMMAND_REPLY = 2
    const val PA_COMMAND_CREATE_PLAYBACK_STREAM = 3
    const val PA_COMMAND_DELETE_PLAYBACK_STREAM = 4
    const val PA_COMMAND_EXIT = 7
    const val PA_COMMAND_AUTH = 8
    const val PA_COMMAND_SET_CLIENT_NAME = 9
    const val PA_COMMAND_LOOKUP_SINK = 10
    const val PA_COMMAND_LOOKUP_SOURCE = 11
    const val PA_COMMAND_DRAIN_PLAYBACK_STREAM = 12
    const val PA_COMMAND_STAT = 13
    const val PA_COMMAND_GET_PLAYBACK_LATENCY = 14
    const val PA_COMMAND_GET_SERVER_INFO = 20
    const val PA_COMMAND_GET_SINK_INFO = 21
    const val PA_COMMAND_GET_SINK_INFO_LIST = 22
    const val PA_COMMAND_GET_SOURCE_INFO = 23
    const val PA_COMMAND_GET_SOURCE_INFO_LIST = 24
    const val PA_COMMAND_GET_MODULE_INFO_LIST = 26
    const val PA_COMMAND_GET_CLIENT_INFO_LIST = 28
    const val PA_COMMAND_GET_SINK_INPUT_INFO = 29
    const val PA_COMMAND_GET_SINK_INPUT_INFO_LIST = 30
    const val PA_COMMAND_SUBSCRIBE = 35
    const val PA_COMMAND_SET_SINK_VOLUME = 36
    const val PA_COMMAND_SET_SINK_INPUT_VOLUME = 37
    const val PA_COMMAND_SET_SINK_MUTE = 39
    const val PA_COMMAND_CORK_PLAYBACK_STREAM = 41
    const val PA_COMMAND_FLUSH_PLAYBACK_STREAM = 42
    const val PA_COMMAND_TRIGGER_PLAYBACK_STREAM = 43
    const val PA_COMMAND_SET_DEFAULT_SINK = 44
    const val PA_COMMAND_SET_PLAYBACK_STREAM_NAME = 46
    const val PA_COMMAND_PREBUF_PLAYBACK_STREAM = 60
    const val PA_COMMAND_REQUEST = 61
    const val PA_COMMAND_SET_SINK_INPUT_MUTE = 69
    const val PA_COMMAND_SET_PLAYBACK_STREAM_BUFFER_ATTR = 72
    const val PA_COMMAND_UPDATE_PLAYBACK_STREAM_SAMPLE_RATE = 74
    const val PA_COMMAND_UPDATE_PLAYBACK_STREAM_PROPLIST = 81
    const val PA_COMMAND_UPDATE_CLIENT_PROPLIST = 82
    const val PA_COMMAND_REMOVE_PLAYBACK_STREAM_PROPLIST = 84
    const val PA_COMMAND_REMOVE_CLIENT_PROPLIST = 85
    const val PA_COMMAND_STARTED = 86

    // Sample formats (pulse/sample.h)
    const val PA_SAMPLE_U8 = 0
    const val PA_SAMPLE_S16LE = 3
    const val PA_SAMPLE_S16BE = 4
    const val PA_SAMPLE_FLOAT32LE = 5
    const val PA_SAMPLE_FLOAT32BE = 6
    const val PA_SAMPLE_S32LE = 7
    const val PA_SAMPLE_S32BE = 8
    const val PA_SAMPLE_S24LE = 9
    const val PA_SAMPLE_S24BE = 10
    const val PA_SAMPLE_S24_32LE = 11
    const val PA_SAMPLE_S24_32BE = 12

    // Error IDs
    const val PA_ERR_INVALID = 3
    const val PA_ERR_NOENTITY = 5
    const val PA_ERR_NOTIMPLEMENTED = 19

    // Tag bytes
    const val PA_TAG_STRING = 't'.code.toByte()
    const val PA_TAG_STRING_NULL = 'N'.code.toByte()
    const val PA_TAG_U32 = 'L'.code.toByte()
    const val PA_TAG_U8 = 'B'.code.toByte()
    const val PA_TAG_U64 = 'R'.code.toByte()
    const val PA_TAG_S64 = 'r'.code.toByte()
    const val PA_TAG_SAMPLE_SPEC = 'a'.code.toByte()
    const val PA_TAG_ARBITRARY = 'x'.code.toByte()
    const val PA_TAG_BOOLEAN_TRUE = '1'.code.toByte()
    const val PA_TAG_BOOLEAN_FALSE = '0'.code.toByte()
    const val PA_TAG_TIMEVAL = 'T'.code.toByte()
    const val PA_TAG_USEC = 'U'.code.toByte()
    const val PA_TAG_CHANNEL_MAP = 'm'.code.toByte()
    const val PA_TAG_CVOLUME = 'v'.code.toByte()
    const val PA_TAG_VOLUME = 'V'.code.toByte()
    const val PA_TAG_PROPLIST = 'P'.code.toByte()
}

data class PulseSampleSpec(
    val format: Int,
    val channels: Int,
    val rate: Int
) {
    fun sampleSizeBytes(): Int = when (format) {
        PulseAudioProtocol.PA_SAMPLE_U8 -> 1
        PulseAudioProtocol.PA_SAMPLE_S16LE,
        PulseAudioProtocol.PA_SAMPLE_S16BE -> 2
        PulseAudioProtocol.PA_SAMPLE_S24LE,
        PulseAudioProtocol.PA_SAMPLE_S24BE -> 3
        PulseAudioProtocol.PA_SAMPLE_FLOAT32LE,
        PulseAudioProtocol.PA_SAMPLE_FLOAT32BE,
        PulseAudioProtocol.PA_SAMPLE_S32LE,
        PulseAudioProtocol.PA_SAMPLE_S32BE,
        PulseAudioProtocol.PA_SAMPLE_S24_32LE,
        PulseAudioProtocol.PA_SAMPLE_S24_32BE -> 4
        else -> 2
    }

    fun frameSize(): Int = sampleSizeBytes() * channels.coerceAtLeast(1)

    fun bytesPerSecond(): Int = frameSize() * rate.coerceAtLeast(1)
}

data class PulseChannelMap(val positions: ByteArray) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PulseChannelMap) return false
        return positions.contentEquals(other.positions)
    }

    override fun hashCode(): Int = positions.contentHashCode()

    companion object {
        val MONO = PulseChannelMap(byteArrayOf(0))
        val STEREO = PulseChannelMap(byteArrayOf(1, 2))
    }
}

data class PulseVolume(val values: LongArray) {
    fun averageGainFloat(): Float {
        if (values.isEmpty()) return 1f
        val avg = values.sum().toDouble() / values.size.toDouble()
        return (avg / PulseAudioProtocol.PA_VOLUME_NORM.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PulseVolume) return false
        return values.contentEquals(other.values)
    }

    override fun hashCode(): Int = values.contentHashCode()

    companion object {
        fun stereoNorm(): PulseVolume = PulseVolume(
            longArrayOf(PulseAudioProtocol.PA_VOLUME_NORM, PulseAudioProtocol.PA_VOLUME_NORM)
        )
    }
}

data class PulseTimeval(val sec: Long, val usec: Long)

data class PstreamFrame(
    val channel: Long,
    val offset: Long,
    val flags: Long,
    val payload: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PstreamFrame) return false
        return channel == other.channel &&
            offset == other.offset &&
            flags == other.flags &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = channel.hashCode()
        result = 31 * result + offset.hashCode()
        result = 31 * result + flags.hashCode()
        result = 31 * result + payload.contentHashCode()
        return result
    }

    companion object {
        fun readFrame(input: InputStream): PstreamFrame? {
            val header = ByteArray(PulseAudioProtocol.FRAME_HEADER_SIZE)
            if (!readFullyOrEof(input, header)) return null

            val length = readUInt32Be(header, 0).toInt()
            if (length < 0 || length > PulseAudioProtocol.MAX_FRAME_BYTES) {
                throw IllegalArgumentException("Invalid PulseAudio frame length: $length")
            }
            val channel = readUInt32Be(header, 4)
            val offsetHi = readUInt32Be(header, 8)
            val offsetLo = readUInt32Be(header, 12)
            val offset = (offsetHi shl 32) or offsetLo
            val flags = readUInt32Be(header, 16)

            val payload = ByteArray(length)
            if (length > 0 && !readFullyExact(input, payload)) {
                throw EOFException("Unexpected EOF while reading PulseAudio frame payload")
            }
            return PstreamFrame(channel = channel, offset = offset, flags = flags, payload = payload)
        }

        fun writeFrame(output: OutputStream, frame: PstreamFrame) {
            val header = ByteArray(PulseAudioProtocol.FRAME_HEADER_SIZE)
            writeUInt32Be(header, 0, frame.payload.size.toLong())
            writeUInt32Be(header, 4, frame.channel)
            writeUInt32Be(header, 8, (frame.offset ushr 32) and 0xFFFFFFFFL)
            writeUInt32Be(header, 12, frame.offset and 0xFFFFFFFFL)
            writeUInt32Be(header, 16, frame.flags)
            output.write(header)
            if (frame.payload.isNotEmpty()) {
                output.write(frame.payload)
            }
            output.flush()
        }

        private fun readFullyOrEof(input: InputStream, buf: ByteArray): Boolean {
            var offset = 0
            while (offset < buf.size) {
                val n = input.read(buf, offset, buf.size - offset)
                if (n < 0) {
                    if (offset == 0) return false
                    throw EOFException("Unexpected EOF while reading PulseAudio frame header")
                }
                offset += n
            }
            return true
        }

        private fun readFullyExact(input: InputStream, buf: ByteArray): Boolean {
            var offset = 0
            while (offset < buf.size) {
                val n = input.read(buf, offset, buf.size - offset)
                if (n < 0) return false
                offset += n
            }
            return true
        }

        private fun readUInt32Be(buf: ByteArray, off: Int): Long {
            return ((buf[off].toLong() and 0xFFL) shl 24) or
                ((buf[off + 1].toLong() and 0xFFL) shl 16) or
                ((buf[off + 2].toLong() and 0xFFL) shl 8) or
                (buf[off + 3].toLong() and 0xFFL)
        }

        private fun writeUInt32Be(buf: ByteArray, off: Int, value: Long) {
            buf[off] = ((value ushr 24) and 0xFFL).toByte()
            buf[off + 1] = ((value ushr 16) and 0xFFL).toByte()
            buf[off + 2] = ((value ushr 8) and 0xFFL).toByte()
            buf[off + 3] = (value and 0xFFL).toByte()
        }
    }
}

class TagStructWriter {
    private val out = ByteArrayOutputStream()

    fun putString(value: String?): TagStructWriter {
        if (value == null) {
            out.write(PulseAudioProtocol.PA_TAG_STRING_NULL.toInt())
        } else {
            out.write(PulseAudioProtocol.PA_TAG_STRING.toInt())
            out.write(value.toByteArray(StandardCharsets.UTF_8))
            out.write(0)
        }
        return this
    }

    fun putU32(value: Long): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_U32.toInt())
        writeU32Raw(value)
        return this
    }

    fun putU32(value: Int): TagStructWriter = putU32(value.toLong() and 0xFFFFFFFFL)

    fun putU8(value: Int): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_U8.toInt())
        out.write(value and 0xFF)
        return this
    }

    fun putU64(value: Long): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_U64.toInt())
        writeU64Raw(value)
        return this
    }

    fun putS64(value: Long): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_S64.toInt())
        writeU64Raw(value)
        return this
    }

    fun putBoolean(value: Boolean): TagStructWriter {
        out.write((if (value) PulseAudioProtocol.PA_TAG_BOOLEAN_TRUE else PulseAudioProtocol.PA_TAG_BOOLEAN_FALSE).toInt())
        return this
    }

    fun putUsec(usec: Long): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_USEC.toInt())
        writeU64Raw(usec)
        return this
    }

    fun putTimeval(tv: PulseTimeval): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_TIMEVAL.toInt())
        writeU32Raw(tv.sec)
        writeU32Raw(tv.usec)
        return this
    }

    fun putArbitrary(bytes: ByteArray): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_ARBITRARY.toInt())
        writeU32Raw(bytes.size.toLong())
        out.write(bytes)
        return this
    }

    fun putSampleSpec(spec: PulseSampleSpec): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_SAMPLE_SPEC.toInt())
        out.write(spec.format and 0xFF)
        out.write(spec.channels and 0xFF)
        writeU32Raw(spec.rate.toLong())
        return this
    }

    fun putChannelMap(map: PulseChannelMap): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_CHANNEL_MAP.toInt())
        out.write(map.positions.size and 0xFF)
        out.write(map.positions)
        return this
    }

    fun putCVolume(volume: PulseVolume): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_CVOLUME.toInt())
        out.write(volume.values.size and 0xFF)
        for (v in volume.values) {
            writeU32Raw(v)
        }
        return this
    }

    fun putVolume(volume: Long): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_VOLUME.toInt())
        writeU32Raw(volume)
        return this
    }

    fun putProplist(props: Map<String, ByteArray>): TagStructWriter {
        out.write(PulseAudioProtocol.PA_TAG_PROPLIST.toInt())
        for ((k, v) in props) {
            putString(k)
            putU32(v.size)
            putArbitrary(v)
        }
        putString(null)
        return this
    }

    fun toByteArray(): ByteArray = out.toByteArray()

    private fun writeU32Raw(v: Long) {
        out.write(((v ushr 24) and 0xFFL).toInt())
        out.write(((v ushr 16) and 0xFFL).toInt())
        out.write(((v ushr 8) and 0xFFL).toInt())
        out.write((v and 0xFFL).toInt())
    }

    private fun writeU64Raw(v: Long) {
        out.write(((v ushr 56) and 0xFFL).toInt())
        out.write(((v ushr 48) and 0xFFL).toInt())
        out.write(((v ushr 40) and 0xFFL).toInt())
        out.write(((v ushr 32) and 0xFFL).toInt())
        out.write(((v ushr 24) and 0xFFL).toInt())
        out.write(((v ushr 16) and 0xFFL).toInt())
        out.write(((v ushr 8) and 0xFFL).toInt())
        out.write((v and 0xFFL).toInt())
    }
}

class TagStructReader(private val data: ByteArray) {
    private var pos = 0

    fun hasRemaining(): Boolean = pos < data.size

    fun readString(): String? {
        val tag = readTag()
        if (tag == PulseAudioProtocol.PA_TAG_STRING_NULL) return null
        requireTag(tag, PulseAudioProtocol.PA_TAG_STRING)
        val start = pos
        while (pos < data.size && data[pos] != 0.toByte()) {
            pos++
        }
        if (pos >= data.size) throw EOFException("Unterminated PulseAudio string")
        val str = String(data, start, pos - start, StandardCharsets.UTF_8)
        pos++ // skip NUL
        return str
    }

    fun readU32(): Long {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_U32)
        return readU32Raw()
    }

    fun readU8(): Int {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_U8)
        return readByteUnsigned()
    }

    fun readU64(): Long {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_U64)
        return readU64Raw()
    }

    fun readS64(): Long {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_S64)
        return readU64Raw()
    }

    fun readBoolean(): Boolean {
        return when (val tag = readTag()) {
            PulseAudioProtocol.PA_TAG_BOOLEAN_TRUE -> true
            PulseAudioProtocol.PA_TAG_BOOLEAN_FALSE -> false
            else -> throw IllegalArgumentException("Expected boolean tag, got '${tag.toInt().toChar()}' (0x${(tag.toInt() and 0xFF).toString(16)})")
        }
    }

    fun readUsec(): Long {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_USEC)
        return readU64Raw()
    }

    fun readTimeval(): PulseTimeval {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_TIMEVAL)
        val sec = readU32Raw()
        val usec = readU32Raw()
        return PulseTimeval(sec = sec, usec = usec)
    }

    fun readArbitrary(): ByteArray {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_ARBITRARY)
        val len = readU32Raw().toInt()
        if (len < 0 || pos + len > data.size) {
            throw EOFException("Invalid arbitrary payload length: $len")
        }
        val bytes = data.copyOfRange(pos, pos + len)
        pos += len
        return bytes
    }

    fun readSampleSpec(): PulseSampleSpec {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_SAMPLE_SPEC)
        val format = readByteUnsigned()
        val channels = readByteUnsigned()
        val rate = readU32Raw().toInt()
        return PulseSampleSpec(format = format, channels = channels, rate = rate)
    }

    fun readChannelMap(): PulseChannelMap {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_CHANNEL_MAP)
        val channels = readByteUnsigned()
        if (pos + channels > data.size) throw EOFException("Truncated channel map")
        val positions = data.copyOfRange(pos, pos + channels)
        pos += channels
        return PulseChannelMap(positions)
    }

    fun readCVolume(): PulseVolume {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_CVOLUME)
        val channels = readByteUnsigned()
        val values = LongArray(channels) { readU32Raw() }
        return PulseVolume(values)
    }

    fun readVolume(): Long {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_VOLUME)
        return readU32Raw()
    }

    fun readProplist(): Map<String, ByteArray> {
        requireTag(readTag(), PulseAudioProtocol.PA_TAG_PROPLIST)
        val result = LinkedHashMap<String, ByteArray>()
        while (true) {
            val key = readString() ?: break
            readU32() // value length (duplicated before arbitrary tag)
            val value = readArbitrary()
            result[key] = value
        }
        return result
    }

    private fun readTag(): Byte {
        if (pos >= data.size) throw EOFException("Unexpected end of TagStruct")
        return data[pos++]
    }

    private fun requireTag(actual: Byte, expected: Byte) {
        if (actual != expected) {
            throw IllegalArgumentException(
                "Expected tag '${expected.toInt().toChar()}' (0x${(expected.toInt() and 0xFF).toString(16)}), " +
                    "got '${actual.toInt().toChar()}' (0x${(actual.toInt() and 0xFF).toString(16)}) at pos ${pos - 1}"
            )
        }
    }

    private fun readByteUnsigned(): Int {
        if (pos >= data.size) throw EOFException("Unexpected end of TagStruct")
        return data[pos++].toInt() and 0xFF
    }

    private fun readU32Raw(): Long {
        if (pos + 4 > data.size) throw EOFException("Unexpected end of TagStruct reading U32")
        val v = ((data[pos].toLong() and 0xFFL) shl 24) or
            ((data[pos + 1].toLong() and 0xFFL) shl 16) or
            ((data[pos + 2].toLong() and 0xFFL) shl 8) or
            (data[pos + 3].toLong() and 0xFFL)
        pos += 4
        return v
    }

    private fun readU64Raw(): Long {
        if (pos + 8 > data.size) throw EOFException("Unexpected end of TagStruct reading U64")
        val v = ((data[pos].toLong() and 0xFFL) shl 56) or
            ((data[pos + 1].toLong() and 0xFFL) shl 48) or
            ((data[pos + 2].toLong() and 0xFFL) shl 40) or
            ((data[pos + 3].toLong() and 0xFFL) shl 32) or
            ((data[pos + 4].toLong() and 0xFFL) shl 24) or
            ((data[pos + 5].toLong() and 0xFFL) shl 16) or
            ((data[pos + 6].toLong() and 0xFFL) shl 8) or
            (data[pos + 7].toLong() and 0xFFL)
        pos += 8
        return v
    }
}

object PulsePcmConverter {
    fun toAndroidPcm(src: ByteArray, sampleFormat: Int): ByteArray {
        return when (sampleFormat) {
            PulseAudioProtocol.PA_SAMPLE_U8,
            PulseAudioProtocol.PA_SAMPLE_S16LE,
            PulseAudioProtocol.PA_SAMPLE_FLOAT32LE -> src

            PulseAudioProtocol.PA_SAMPLE_S16BE -> {
                val out = ByteArray(src.size)
                var i = 0
                while (i + 1 < src.size) {
                    out[i] = src[i + 1]
                    out[i + 1] = src[i]
                    i += 2
                }
                out
            }

            PulseAudioProtocol.PA_SAMPLE_FLOAT32BE -> {
                val out = ByteArray(src.size)
                var i = 0
                while (i + 3 < src.size) {
                    out[i] = src[i + 3]
                    out[i + 1] = src[i + 2]
                    out[i + 2] = src[i + 1]
                    out[i + 3] = src[i]
                    i += 4
                }
                out
            }

            PulseAudioProtocol.PA_SAMPLE_S32LE -> {
                val count = src.size / 4
                val out = ByteArray(count * 2)
                var s = 0
                var d = 0
                while (s + 3 < src.size) {
                    out[d] = src[s + 2]
                    out[d + 1] = src[s + 3]
                    s += 4
                    d += 2
                }
                out
            }

            PulseAudioProtocol.PA_SAMPLE_S32BE -> {
                val count = src.size / 4
                val out = ByteArray(count * 2)
                var s = 0
                var d = 0
                while (s + 3 < src.size) {
                    out[d] = src[s + 1]
                    out[d + 1] = src[s]
                    s += 4
                    d += 2
                }
                out
            }

            PulseAudioProtocol.PA_SAMPLE_S24LE -> {
                val count = src.size / 3
                val out = ByteArray(count * 2)
                var s = 0
                var d = 0
                while (s + 2 < src.size) {
                    out[d] = src[s + 1]
                    out[d + 1] = src[s + 2]
                    s += 3
                    d += 2
                }
                out
            }

            PulseAudioProtocol.PA_SAMPLE_S24BE -> {
                val count = src.size / 3
                val out = ByteArray(count * 2)
                var s = 0
                var d = 0
                while (s + 2 < src.size) {
                    out[d] = src[s + 1]
                    out[d + 1] = src[s]
                    s += 3
                    d += 2
                }
                out
            }

            PulseAudioProtocol.PA_SAMPLE_S24_32LE -> {
                val count = src.size / 4
                val out = ByteArray(count * 2)
                var s = 0
                var d = 0
                while (s + 3 < src.size) {
                    out[d] = src[s + 1]
                    out[d + 1] = src[s + 2]
                    s += 4
                    d += 2
                }
                out
            }

            PulseAudioProtocol.PA_SAMPLE_S24_32BE -> {
                val count = src.size / 4
                val out = ByteArray(count * 2)
                var s = 0
                var d = 0
                while (s + 3 < src.size) {
                    out[d] = src[s + 2]
                    out[d + 1] = src[s + 1]
                    s += 4
                    d += 2
                }
                out
            }

            else -> src
        }
    }
}
