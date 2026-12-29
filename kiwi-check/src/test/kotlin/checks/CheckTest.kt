package checks

import io.github.kiwiwhale.kiwi.check.*
import io.github.kiwiwhale.kiwi.check.annotation.Cleanup
import io.github.kiwiwhale.kiwi.check.annotation.Setup
import io.github.kiwiwhale.kiwi.check.annotation.Skip
import io.github.kiwiwhale.kiwi.check.annotation.Test
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

class CheckTest {
    private val steps = ArrayList<String>()

    @Setup
    fun prepare() {
        steps += "setup"
    }

    @Cleanup
    fun done() {
        steps.clear()
    }

    @Test
    fun `runs setup first, on a new object`() {
        steps shouldBe listOf("setup")
    }

    @Test
    suspend fun `runs suspending tests`() {
        delay(1.milliseconds)
        steps shouldContain "setup"
    }

    @Test
    fun `says what was expected`() {
        val failure = assertFailsWith<AssertionError> { assertEquals("a", "b") }
        assertNotNull(failure.message) shouldBe "expected \"a\" but was \"b\""
        assertFailsWith<AssertionError> { assertFailsWith<IllegalStateException> { } }
    }

    @Skip("shows that a skipped test does not run")
    @Test
    fun `is skipped`() {
        fail("must not run")
    }
}

val blockTests = tests("blocks") {
    var ready = false
    setup { ready = true }
    test("runs a block") { ready shouldBe true }
    skip("skips a block") { fail("must not run") }
}
