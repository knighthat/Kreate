package com.metrolist.innertubex.sabr

private const val MAX_PROTOBUF_FIELD_NUMBER = 536_870_911
private const val FIRST_RESERVED_FIELD_NUMBER = 19_000
private const val LAST_RESERVED_FIELD_NUMBER = 19_999

private fun isValidProtobufFieldNumber(field: Long): Boolean =
    field in 1..MAX_PROTOBUF_FIELD_NUMBER.toLong() && field !in FIRST_RESERVED_FIELD_NUMBER.toLong()..LAST_RESERVED_FIELD_NUMBER.toLong()

internal class ProtoWriter(
    initialCapacity: Int = 256,
) {
    private var buffer = ByteArray(initialCapacity.coerceAtLeast(1))
    private var size = 0
    private var childWriter: ProtoWriter? = null

    fun reset() {
        size = 0
    }

    private fun child(): ProtoWriter = (childWriter ?: ProtoWriter().also { childWriter = it }).also { it.reset() }

    private fun messageBytes(
        field: Int,
        value: ProtoWriter,
    ) {
        tag(field, WIRE_LENGTH_DELIMITED)
        varint(value.size.toLong())
        append(value.buffer, value.size)
    }

    fun int32(
        field: Int,
        value: Int,
    ) {
        tag(field, WIRE_VARINT)
        varint(value.toLong())
    }

    fun int64(
        field: Int,
        value: Long,
    ) {
        tag(field, WIRE_VARINT)
        varint(value)
    }

    fun bool(
        field: Int,
        value: Boolean,
    ) = int32(field, if (value) 1 else 0)

    fun float(
        field: Int,
        value: Float,
    ) {
        tag(field, WIRE_FIXED32)
        fixed32(value.toRawBits())
    }

    fun string(
        field: Int,
        value: String,
    ) = bytes(field, value.encodeToByteArray())

    fun bytes(
        field: Int,
        value: ByteArray,
    ) {
        tag(field, WIRE_LENGTH_DELIMITED)
        varint(value.size.toLong())
        append(value)
    }

    fun packedInt32(
        field: Int,
        values: Collection<Int>,
    ) {
        val packed = child()
        values.forEach { packed.varint(it.toLong()) }
        messageBytes(field, packed)
    }

    fun packedInt32(
        field: Int,
        emit: ((Int) -> Unit) -> Unit,
    ) {
        val packed = child()
        emit { packed.varint(it.toLong()) }
        messageBytes(field, packed)
    }

    fun message(
        field: Int,
        block: ProtoWriter.() -> Unit,
    ) {
        messageBytes(field, child().apply(block))
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)

    private fun tag(
        field: Int,
        wireType: Int,
    ) {
        require(isValidProtobufFieldNumber(field.toLong())) { "Invalid protobuf field number $field" }
        varint((field.toLong() shl 3) or wireType.toLong())
    }

    private fun varint(input: Long) {
        var value = input
        while (true) {
            if ((value and -0x80L) == 0L) {
                append(value.toByte())
                return
            }
            append(((value and 0x7fL) or 0x80L).toByte())
            value = value ushr 7
        }
    }

    private fun fixed32(value: Int) {
        append(value.toByte())
        append((value ushr 8).toByte())
        append((value ushr 16).toByte())
        append((value ushr 24).toByte())
    }

    private fun append(value: Byte) {
        ensureCapacity(1)
        buffer[size++] = value
    }

    private fun append(
        value: ByteArray,
        count: Int = value.size,
    ) {
        ensureCapacity(count)
        value.copyInto(buffer, destinationOffset = size, endIndex = count)
        size += count
    }

    private fun ensureCapacity(extra: Int) {
        val required = size + extra
        if (required <= buffer.size) return
        var capacity = buffer.size
        while (capacity < required) capacity = (capacity * 2).coerceAtLeast(required)
        buffer = buffer.copyOf(capacity)
    }

    private companion object {
        const val WIRE_VARINT = 0
        const val WIRE_LENGTH_DELIMITED = 2
        const val WIRE_FIXED32 = 5
    }
}

internal class ProtoReader(
    private val data: ByteArray,
    from: Int = 0,
    private val limit: Int = data.size,
) {
    init {
        require(from >= 0 && from <= limit && limit <= data.size) { "Invalid protobuf input range" }
    }

    var position: Int = from
        private set

    val hasRemaining: Boolean
        get() = position < limit

    fun tag(): ProtoTag {
        val raw = varint()
        val field = raw ushr 3
        if (!isValidProtobufFieldNumber(field)) throw SabrProtocolException("Invalid protobuf field number $field")
        return ProtoTag(raw)
    }

    fun varint(): Long {
        var result = 0L
        var shift = 0
        repeat(10) {
            if (position >= limit) throw SabrProtocolException("Truncated protobuf varint")
            val byte = data[position++].toInt() and 0xff
            if (shift == 63 && ((byte and 0x7f) > 1 || (byte and 0x80) != 0)) {
                throw SabrProtocolException("Protobuf varint overflows 64 bits")
            }
            result = result or ((byte and 0x7f).toLong() shl shift)
            if ((byte and 0x80) == 0) return result
            shift += 7
        }
        throw SabrProtocolException("Protobuf varint is too long")
    }

    fun bool(): Boolean {
        val value = varint()
        if (value < 0) throw SabrProtocolException("Invalid protobuf boolean $value")
        return value != 0L
    }

    fun bytes(maxSize: Int = Int.MAX_VALUE): ByteArray {
        val length = readLength(maxSize)
        val end = position + length
        return data.copyOfRange(position, end).also { position = end }
    }

    fun slice(maxSize: Int = Int.MAX_VALUE): ProtoReader {
        val length = readLength(maxSize)
        val start = position
        val end = start + length
        position = end
        return ProtoReader(data, start, end)
    }

    fun string(maxSize: Int = Int.MAX_VALUE): String {
        val length = readLength(maxSize)
        val end = position + length
        return data.decodeToString(startIndex = position, endIndex = end).also { position = end }
    }

    fun readRemainingUtf8(): String = data.decodeToString(startIndex = position, endIndex = limit).also { position = limit }

    private fun readLength(maxSize: Int): Int {
        val length = varint()
        if (length < 0 || length > Int.MAX_VALUE) throw SabrProtocolException("Invalid protobuf length $length")
        if (length > maxSize) throw SabrProtocolException("Protobuf field exceeded $maxSize bytes")
        val end = position + length.toInt()
        if (end < position || end > limit) throw SabrProtocolException("Truncated protobuf field")
        return length.toInt()
    }

    fun skip(tag: ProtoTag) {
        when (tag.wireType) {
            0 -> varint()
            1 -> advance(8)
            2 -> advanceLengthDelimited()
            5 -> advance(4)
            else -> throw SabrProtocolException("Unsupported protobuf wire type ${tag.wireType}")
        }
    }

    private fun advanceLengthDelimited() {
        val length = varint()
        if (length < 0 || length > Int.MAX_VALUE) throw SabrProtocolException("Invalid protobuf length $length")
        advance(length.toInt())
    }

    private fun advance(count: Int) {
        val end = position + count
        if (end < position || end > limit) throw SabrProtocolException("Truncated protobuf field")
        position = end
    }
}

@JvmInline
internal value class ProtoTag(
    val raw: Long,
) {
    val field: Int
        get() = (raw ushr 3).toInt()

    val wireType: Int
        get() = (raw and 7L).toInt()
}
