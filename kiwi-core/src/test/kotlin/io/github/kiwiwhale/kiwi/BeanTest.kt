package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.annotation.Bean
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.check.*
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.di.Container
import io.github.kiwiwhale.kiwi.i18n.Translations
import java.io.File
import java.nio.file.Files

class BeanTest {
    class Clock(val zone: String)
    interface Quotes { val name: String }
    class Fixed(override val name: String) : Quotes

    class Settings {
        var made = 0

        @Bean fun clock() = Clock("UTC").also { made++ }
        @Bean @Profile("dev") fun fake(): Quotes = Fixed("fake")
        @Bean @Profile("!dev") fun real(clock: Clock): Quotes = Fixed("real ${clock.zone}")
    }

    class Reader(val quotes: Quotes, val clock: Clock, val all: List<Quotes>)

    class Chicken {
        @Bean fun egg(chicken: Fixed) = Clock(chicken.name)
        @Bean fun hen(clock: Clock) = Fixed(clock.zone)
    }

    private fun container(profile: String) =
        Container(Configuration(mapOf("kiwi.profile" to profile))).apply { register(Settings::class, Reader::class) }

    @Test
    fun `beans are injected once and follow the profile`() {
        val production = container("prod")
        val reader = production.get<Reader>()
        assertEquals("real UTC", reader.quotes.name)
        assertEquals(1, reader.all.size)
        assertEquals(1, production.get<Settings>().made)
        assertSame(reader.clock, production.get<Clock>())
        assertEquals("fake", container("dev").get<Reader>().quotes.name)
    }

    @Test
    fun `components do not include bean results`() {
        assertEquals(2, container("prod").createAll().size)
    }

    @Test
    fun `reports a cycle between beans`() {
        val container = Container().apply { register(Chicken::class) }
        assertContains(assertFailsWith<KiwiException> { container.createAll() }.message!!, "Circular dependency")
    }

    @Test
    fun `profiles can be negated and combined`() {
        val configuration = Configuration(mapOf("kiwi.profile" to "dev, local"))
        assertTrue(configuration.matches("local"))
        assertTrue(configuration.matches("!prod"))
        assertTrue(!configuration.matches("prod", "test"))
        assertEquals("KIWI_PROFILE", Configuration.environmentName("kiwi.profile"))
    }

    @Test
    fun `translations fall back by language`() {
        val directory = Files.createTempDirectory("lang").toFile()
        File(directory, "en.properties").writeText("hi=Hi {name}\nbye=Bye\n")
        File(directory, "ko.properties").writeText("hi={name} 안녕\n")
        val translations = Translations(javaClass.classLoader, "en", directory)
        assertEquals("kim 안녕", translations.get("hi", "ko", "name" to "kim"))
        assertEquals("Hi {name}", translations.get("hi", "en-GB"))
        assertEquals("Bye", translations.get("bye", "ko"))
        assertEquals("nope", translations.get("nope", "ko"))
        assertNull(translations.find("hi2", "../../x"))
        directory.deleteRecursively()
    }
}
