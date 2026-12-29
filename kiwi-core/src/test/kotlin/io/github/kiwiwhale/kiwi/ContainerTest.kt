package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.annotation.Config
import io.github.kiwiwhale.kiwi.annotation.Primary
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.di.Container

class A(val b: B)
class B(val a: A)
class WithDefault(val name: String = "default")

interface Shape
class Circle : Shape
@Primary
class Square : Shape
class UsesShape(val shape: Shape, val all: List<Shape>)

@Config("db")
data class DatabaseConfig(val url: String, val poolSize: Int = 4)

class ContainerTest {
    @Test
    fun `reports circular dependencies`() {
        val container = Container().apply { register(A::class, B::class) }
        val error = assertFailsWith<KiwiException> { container.createAll() }
        assertContains(error.message!!, "A -> B -> A")
    }

    @Test
    fun `keeps default parameters`() {
        val container = Container().apply { register(WithDefault::class) }
        assertEquals("default", container.get<WithDefault>().name)
    }

    @Test
    fun `keeps default lists`() {
        val container = Container().apply { register(OptionalList::class) }
        assertEquals(listOf("a"), container.get<OptionalList>().names)
    }

    @Test
    fun `resolves interfaces with primary and lists`() {
        val container = Container().apply { register(Circle::class, Square::class, UsesShape::class) }
        val uses = container.get<UsesShape>()
        assertEquals(Square::class, uses.shape::class)
        assertEquals(2, uses.all.size)
    }

    @Test
    fun `binds configuration with environment priority`() {
        val configuration = Configuration(
            mapOf("db.url" to "file", "db.poolSize" to "8"),
            mapOf("DB_URL" to "env"),
        )
        val container = Container(configuration).apply { register(DatabaseConfig::class) }
        assertEquals(DatabaseConfig("env", 8), container.get<DatabaseConfig>())
    }
}

class OptionalList(val names: List<String> = listOf("a"))
