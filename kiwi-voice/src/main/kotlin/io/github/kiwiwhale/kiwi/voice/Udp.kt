package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.KiwiException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer

internal class VoiceSocket(host: String, port: Int) : AutoCloseable {
    private val server = InetSocketAddress(host, port)
    private val socket = DatagramSocket().apply { connect(server) }

    /** Asks the voice server which address it sees us at, which is what it has to send audio to. */
    fun discover(ssrc: Int): Pair<String, Int> {
        val request = ByteBuffer.allocate(74).putShort(1).putShort(70).putInt(ssrc).array()
        val reply = DatagramPacket(ByteArray(74), 74)
        socket.soTimeout = 2000
        repeat(3) {
            socket.send(DatagramPacket(request, request.size, server))
            try {
                socket.receive(reply)
                val data = ByteBuffer.wrap(reply.data)
                if (reply.length == 74 && data.getShort(0).toInt() == 2) {
                    val address = reply.data.copyOfRange(8, 72).takeWhile { it != 0.toByte() }.toByteArray()
                    socket.soTimeout = 0
                    return address.decodeToString() to (data.getShort(72).toInt() and 0xFFFF)
                }
            } catch (_: SocketTimeoutException) {
            }
        }
        throw KiwiException("The voice server did not answer over UDP. Check that outgoing UDP is allowed")
    }

    fun send(packet: ByteArray) {
        try {
            socket.send(DatagramPacket(packet, packet.size, server))
        } catch (_: java.io.IOException) {
            // A lost packet is a short gap in the audio, not a reason to stop.
        }
    }

    /** Blocks until a packet arrives. null once the socket is closed. */
    fun receive(buffer: ByteArray): Int? {
        val packet = DatagramPacket(buffer, buffer.size)
        while (true) {
            try {
                socket.receive(packet)
                return packet.length
            } catch (_: SocketException) {
                if (socket.isClosed) return null
            }
        }
    }

    override fun close() = socket.close()
}
