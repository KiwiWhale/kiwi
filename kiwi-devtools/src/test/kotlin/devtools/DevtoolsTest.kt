package io.github.kiwiwhale.kiwi.devtools

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import java.io.File
import java.nio.file.Files

class DevtoolsTest {
    private fun directory() = Files.createTempDirectory("kiwi-dev").toFile().apply { deleteOnExit() }

    @Test
    fun `waits for the build to finish writing`() {
        val root = directory()
        val before = snapshot(listOf(root))
        var looks = 0
        val after = awaitChange(listOf(root), before, pause = {
            // A file appears, grows once, then stays.
            when (++looks) {
                1 -> File(root, "A.class").writeText("a")
                2 -> File(root, "A.class").writeText("ab")
            }
        })
        assertEquals(3, looks)
        assertEquals(setOf(File(root, "A.class").path), after.keys)
    }

    @Test
    fun `lists a resource once`() {
        val root = directory()
        File(root, "hello.txt").writeText("hi")
        val parent = RestartLoader(listOf(root), javaClass.classLoader)
        val loader = RestartLoader(listOf(root), parent)
        assertEquals(1, loader.getResources("hello.txt").toList().size)
        assertTrue(loader.getResource("hello.txt") != null)
    }

    @Test
    fun `stays off without a build directory`() {
        // The test runner's main is in a jar or a kiwi directory, neither of which is watched.
        assertTrue(!Devtools().supervised)
    }
}
