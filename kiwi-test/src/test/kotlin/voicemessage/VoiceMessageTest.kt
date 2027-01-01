package voicemessage

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.test.kiwiTest
import java.io.ByteArrayOutputStream

// Two header pages and one page of audio, 20 ms a packet.
fun ogg(packets: List<Int>): ByteArray {
    val out = ByteArrayOutputStream()
    fun page(granule: Long, sizes: List<ByteArray>) {
        out.write("OggS".toByteArray())
        out.write(byteArrayOf(0, 0))
        repeat(8) { out.write((granule shr (8 * it)).toInt()) }
        repeat(12) { out.write(0) }
        out.write(sizes.size)
        sizes.forEach { out.write(it.size) }
        sizes.forEach { out.write(it) }
    }
    page(0, listOf("OpusHead".toByteArray() + byteArrayOf(1, 1, 0, 0) + ByteArray(7)))
    page(0, listOf("OpusTags".toByteArray() + ByteArray(8)))
    page(packets.size * 960L, packets.map { ByteArray(it) { 1 } })
    return out.toByteArray()
}

@KiwiApplication
class VoiceBot

@Component
class VoiceCommands {
    @Command("say")
    fun say() = message { voiceMessage(ogg(List(100) { if (it < 50) 40 else 120 })) }
}

class VoiceMessageTest {
    @Test
    fun sendsAVoiceMessage() = kiwiTest<VoiceBot> {
        slash("say")
        val body = discord.calls.last { it.files.isNotEmpty() }.body!!
        assertContains(body, "\"flags\":8192")
        assertContains(body, "\"duration_secs\":2.0")
        assertContains(body, "\"waveform\":\"")
    }

    @Test
    fun takesNothingElse() {
        assertFailsWith<KiwiException> { message { content = "hi"; voiceMessage(ogg(listOf(10))) } }
        assertFailsWith<KiwiException> { message { voiceMessage(byteArrayOf(1, 2, 3)) } }
    }
}
