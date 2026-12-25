package eu.kanade.tachiyomi.data.cache

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DeleteOldestFilesTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `only the oldest files go, until the rest fits`() {
        listOf("old" to 1_000L, "new" to 3_000L, "middle" to 2_000L).forEach { (name, time) ->
            File(directory, name).run {
                writeBytes(ByteArray(10))
                setLastModified(time)
            }
        }

        deleteOldestFiles(directory, maxSize = 30)
        directory.list().orEmpty().toList() shouldContainExactlyInAnyOrder listOf("old", "middle", "new")

        deleteOldestFiles(directory, maxSize = 15)
        directory.list().orEmpty().toList() shouldContainExactlyInAnyOrder listOf("new")
    }
}
