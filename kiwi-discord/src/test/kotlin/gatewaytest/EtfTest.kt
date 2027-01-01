package gatewaytest

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.discord.gateway.Etf
import kotlinx.serialization.json.Json

class EtfTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun readsWhatDiscordSends() {
        // #{id => 175928847299117063, <<"n">> => nil, <<"l">> => [1, 2]}
        val term = bytes(
            131, 116, 0, 0, 0, 3,
            119, 2, 105, 100, 110, 8, 0, 7, 0, 2, 193, 90, 6, 113, 2,
            109, 0, 0, 0, 1, 110, 119, 3, 110, 105, 108,
            109, 0, 0, 0, 1, 108, 107, 0, 2, 1, 2,
        )
        assertEquals("""{"id":"175928847299117063","n":null,"l":[1,2]}""", Etf.decode(term).toString())
    }

    @Test
    fun writesWhatItCanRead() {
        val json = Json.parseToJsonElement("""{"a":[1,-5,70000,1.5,true,null,"키위",[]]}""")
        assertEquals(json.toString(), Etf.decode(Etf.encode(json)).toString())
    }

    @Test
    fun refusesBrokenData() {
        assertFailsWith<KiwiException> { Etf.decode(bytes(131, 108, 127, 0, 0, 0)) }
        assertFailsWith<KiwiException> { Etf.decode(bytes(1, 2, 3)) }
    }
}
