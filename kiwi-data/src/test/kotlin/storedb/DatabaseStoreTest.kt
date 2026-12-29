package storedb

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertNull
import io.github.kiwiwhale.kiwi.data.DatabaseStore
import io.github.kiwiwhale.kiwi.store.Store
import java.io.File

class DatabaseStoreTest {
    @Test
    fun keepsValuesInTheDatabase() {
        val file = File.createTempFile("store", ".db").apply { deleteOnExit() }
        val url = "jdbc:sqlite:${file.path}"
        Store(DatabaseStore(url)).use { store ->
            store["a.one"] = "1"
            store["a.one"] = "2"
            store["a_b"] = "x"
            store.increment("count", 3)
        }
        Store(DatabaseStore(url)).use { store ->
            assertEquals("2", store["a.one"])
            assertEquals(3, store.getInt("count"))
            assertEquals(listOf("a.one"), store.keys("a."))
            assertEquals(listOf("a_b"), store.keys("a_"))
            store.remove("a.one")
            assertNull(store["a.one"])
        }
    }
}
