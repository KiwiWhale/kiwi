package io.github.kiwiwhale.kiwi.discord.gateway

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.math.BigInteger
import java.nio.ByteBuffer

/**
 * Erlang's External Term Format, as far as Discord uses it, read into the same JSON as the other encoding.
 * Ids arrive as large integers and become strings, which is what they are in JSON.
 */
internal object Etf {
    private const val VERSION = 131
    private const val NEW_FLOAT = 70
    private const val SMALL_INTEGER = 97
    private const val INTEGER = 98
    private const val FLOAT = 99
    private const val ATOM = 100
    private const val SMALL_TUPLE = 104
    private const val LARGE_TUPLE = 105
    private const val NIL = 106
    private const val STRING = 107
    private const val LIST = 108
    private const val BINARY = 109
    private const val SMALL_BIG = 110
    private const val LARGE_BIG = 111
    private const val SMALL_ATOM = 115
    private const val MAP = 116
    private const val ATOM_UTF8 = 118
    private const val SMALL_ATOM_UTF8 = 119
    private const val MAX_DEPTH = 64

    fun decode(bytes: ByteArray): JsonElement = try {
        val buffer = ByteBuffer.wrap(bytes)
        if (buffer.byte() != VERSION) fail()
        read(buffer, 0)
    } catch (e: RuntimeException) {
        throw KiwiException("Discord sent data that isn't ETF", e)
    }

    private fun read(buffer: ByteBuffer, depth: Int): JsonElement {
        if (depth > MAX_DEPTH) fail()
        return when (val tag = buffer.byte()) {
            SMALL_INTEGER -> JsonPrimitive(buffer.byte())
            INTEGER -> JsonPrimitive(buffer.getInt())
            NEW_FLOAT -> JsonPrimitive(buffer.getDouble())
            FLOAT -> JsonPrimitive(buffer.text(31).trimEnd('\u0000').toDouble())
            ATOM, ATOM_UTF8 -> atom(buffer.text(buffer.short()))
            SMALL_ATOM, SMALL_ATOM_UTF8 -> atom(buffer.text(buffer.byte()))
            BINARY -> JsonPrimitive(buffer.text(buffer.getInt()))
            NIL -> JsonArray(emptyList())
            // A list of small numbers, packed as bytes.
            STRING -> JsonArray(List(buffer.short()) { JsonPrimitive(buffer.byte()) })
            LIST -> {
                val size = buffer.count()
                val items = List(size) { read(buffer, depth + 1) }
                if (buffer.byte() != NIL) fail()
                JsonArray(items)
            }
            SMALL_TUPLE -> JsonArray(List(buffer.byte()) { read(buffer, depth + 1) })
            LARGE_TUPLE -> JsonArray(List(buffer.count()) { read(buffer, depth + 1) })
            SMALL_BIG -> big(buffer, buffer.byte())
            LARGE_BIG -> big(buffer, buffer.count())
            MAP -> {
                val size = buffer.count()
                val map = LinkedHashMap<String, JsonElement>()
                repeat(size) {
                    val key = read(buffer, depth + 1) as? JsonPrimitive ?: fail()
                    map[key.content] = read(buffer, depth + 1)
                }
                JsonObject(map)
            }
            else -> throw IllegalStateException("tag $tag")
        }
    }

    private fun atom(name: String): JsonElement = when (name) {
        "nil", "null" -> JsonNull
        "true" -> JsonPrimitive(true)
        "false" -> JsonPrimitive(false)
        else -> JsonPrimitive(name)
    }

    private fun big(buffer: ByteBuffer, size: Int): JsonPrimitive {
        if (size < 0 || size > buffer.remaining()) fail()
        val negative = buffer.byte() != 0
        // Little-endian on the wire.
        val magnitude = ByteArray(size).also { buffer.get(it) }.reversedArray()
        val value = BigInteger(1, magnitude)
        return JsonPrimitive((if (negative) value.negate() else value).toString())
    }

    private fun ByteBuffer.byte() = get().toInt() and 0xFF

    private fun ByteBuffer.short() = getShort().toInt() and 0xFFFF

    // Every item takes at least a byte, so a larger count is nonsense and not worth allocating for.
    private fun ByteBuffer.count() = getInt().also { if (it < 0 || it > remaining()) fail() }

    private fun ByteBuffer.text(size: Int): String {
        if (size < 0 || size > remaining()) fail()
        return String(ByteArray(size).also { get(it) }, Charsets.UTF_8)
    }

    private fun fail(): Nothing = throw IllegalStateException("malformed")

    fun encode(value: JsonElement): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeByte(VERSION)
            write(it, value)
        }
        return bytes.toByteArray()
    }

    private fun write(out: DataOutputStream, value: JsonElement) {
        when (value) {
            JsonNull -> atom(out, "nil")
            is JsonPrimitive -> when {
                value.isString -> binary(out, value.content)
                value.booleanOrNull != null -> atom(out, value.content)
                else -> number(out, value.content)
            }
            is JsonObject -> {
                out.writeByte(MAP)
                out.writeInt(value.size)
                value.forEach { [key, item] ->
                    binary(out, key)
                    write(out, item)
                }
            }
            is JsonArray -> {
                if (value.isNotEmpty()) {
                    out.writeByte(LIST)
                    out.writeInt(value.size)
                    value.forEach { write(out, it) }
                }
                out.writeByte(NIL)
            }
        }
    }

    private fun atom(out: DataOutputStream, name: String) {
        out.writeByte(SMALL_ATOM_UTF8)
        out.writeByte(name.length)
        out.writeBytes(name)
    }

    private fun binary(out: DataOutputStream, text: String) {
        val bytes = text.toByteArray()
        out.writeByte(BINARY)
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun number(out: DataOutputStream, text: String) {
        val whole = text.toBigIntegerOrNull()
        if (whole == null) {
            out.writeByte(NEW_FLOAT)
            out.writeDouble(text.toDouble())
        } else if (whole >= BigInteger.ZERO && whole <= BigInteger.valueOf(255)) {
            out.writeByte(SMALL_INTEGER)
            out.writeByte(whole.toInt())
        } else if (whole.bitLength() <= 31) {
            out.writeByte(INTEGER)
            out.writeInt(whole.toInt())
        } else {
            val magnitude = whole.abs().toByteArray().dropWhile { it == 0.toByte() }.reversed()
            out.writeByte(SMALL_BIG)
            out.writeByte(magnitude.size)
            out.writeByte(if (whole.signum() < 0) 1 else 0)
            out.write(magnitude.toByteArray())
        }
    }
}
