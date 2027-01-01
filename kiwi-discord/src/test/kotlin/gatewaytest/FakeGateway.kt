package gatewaytest

import io.github.kiwiwhale.kiwi.discord.gateway.Etf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.*
import java.util.zip.Deflater
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds

/** Just enough of a WebSocket server to play Discord's side of the gateway. */
class FakeGateway : AutoCloseable {
    class Connection(private val socket: Socket, private val compress: Boolean, private val etf: Boolean) {
        val received = Channel<String>(Channel.UNLIMITED)
        private val input = DataInputStream(socket.getInputStream().buffered())
        private val output: OutputStream = socket.getOutputStream()
        private val deflater = Deflater()

        suspend fun receive(): String = withTimeout(5_000.milliseconds) { received.receive() }

        @Synchronized
        fun send(text: String) {
            val data = if (etf) Etf.encode(Json.parseToJsonElement(text)) else text.toByteArray()
            if (!compress) return frame(if (etf) 0x2 else 0x1, data)
            val out = ByteArrayOutputStream()
            val block = ByteArray(4096)
            deflater.setInput(data)
            do {
                val count = deflater.deflate(block, 0, block.size, Deflater.SYNC_FLUSH)
                out.write(block, 0, count)
            } while (count == block.size)
            frame(0x2, out.toByteArray())
        }

        @Synchronized
        fun close(code: Int) {
            frame(0x8, byteArrayOf((code shr 8).toByte(), code.toByte()))
        }

        fun drop() = socket.close()

        private fun frame(opcode: Int, payload: ByteArray) {
            output.write(0x80 or opcode)
            if (payload.size < 126) output.write(payload.size)
            else {
                output.write(126)
                output.write(payload.size shr 8)
                output.write(payload.size)
            }
            output.write(payload)
            output.flush()
        }

        internal fun read() {
            val _ = runCatching {
                while (true) {
                    val opcode = input.readUnsignedByte() and 0x0F
                    val second = input.readUnsignedByte()
                    var length = (second and 0x7F).toLong()
                    if (length == 126L) length = input.readUnsignedShort().toLong()
                    else if (length == 127L) length = input.readLong()
                    val mask = ByteArray(4).also(input::readFully)
                    val payload = ByteArray(length.toInt()).also(input::readFully)
                    for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
                    if (opcode == 0x8) break
                    if (opcode == 0x1 && !etf) received.trySend(String(payload))
                    if (opcode == 0x2 && etf) received.trySend(Etf.decode(payload).toString())
                }
            }
            val _ = runCatching { socket.close() }
        }
    }

    private val server = ServerSocket(0)
    private val connections = Channel<Connection>(Channel.UNLIMITED)
    val url = "ws://127.0.0.1:${server.localPort}"

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { handshake(socket)?.read() }
            }
        }
    }

    private fun handshake(socket: Socket): Connection? {
        val input = socket.getInputStream()
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) {
            val byte = input.read()
            if (byte < 0) return null
            head.append(byte.toChar())
        }
        val key = head.lines().first { it.startsWith("Sec-WebSocket-Key:", true) }.substringAfter(':').trim()
        val accept = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()),
        )
        socket.getOutputStream().write(
            ("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Accept: $accept\r\n\r\n").toByteArray(),
        )
        val request = head.lines().first()
        val connection = Connection(socket, "compress=zlib-stream" in request, "encoding=etf" in request)
        connections.trySend(connection)
        return connection
    }

    suspend fun accept(): Connection = withTimeout(5_000.milliseconds) { connections.receive() }

    override fun close() = server.close()
}
