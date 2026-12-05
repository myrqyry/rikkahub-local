package me.rerere.rikkahub.data.rag

import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import me.rerere.rikkahub.BuildConfig
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.sqrt

/** Real content URI ingestion, model inference and retrieval; never writes to the user's vector database. */
@RunWith(AndroidJUnit4::class)
class CompressedAudioRagDeviceTest {
    @Test fun compressedFilesIndexAndSearchWithRealFullModel() = runBlocking {
        assumeTrue("Opt-in Symphonia build required", BuildConfig.SYMPHONIA_AUDIO)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val variant = EmbeddingGemma2Variant.FULL
        assertTrue("740M model absent or invalid", variant.verify(variant.file(context)))
        assertTrue(NativeAudioDecoder.available())
        val rows = linkedMapOf<String, VectorEntity>()
        val dao = object : VectorDao {
            override suspend fun getAll() = rows.values.toList()
            override suspend fun insert(entity: VectorEntity) { rows[entity.id] = entity }
            override suspend fun deleteById(id: String) { rows.remove(id) }
            override suspend fun deleteAll() { rows.clear() }
            override suspend fun count() = rows.size
        }
        val backend = EmbeddingGemma2Backend(context, variant)
        val repository = EmbeddingRepository({ backend }, dao, Json {})
        val importer = MediaRagIngestion(context, repository)
        val dir = kotlin.io.path.createTempDirectory(context.cacheDir.toPath(), "symphonia-rag-").toFile()
        try {
            withTimeout(180_000L) {
                for (format in listOf("flac", "mp3", "ogg")) {
                    val file = File(dir, "tone.$format")
                    instrumentation.context.assets.open("symphonia/tone.$format").use { source ->
                        file.outputStream().use { source.copyTo(it) }
                    }
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                    val result = importer.ingest(uri, variant)
                    assertEquals(MediaImportFormat.AUDIO, result.format)
                    assertEquals(1, result.indexed)
                }
                assertEquals(3, dao.count())
                for (row in rows.values) {
                    assertEquals(variant.spaceId, row.embeddingSpaceId)
                    val vector = EmbeddingRepository.bytesToFloatArray(row.embedding)
                    assertEquals(768, vector.size)
                    assertTrue(vector.all { it.isFinite() })
                    assertTrue(sqrt(vector.sumOf { (it * it).toDouble() }) in 0.95..1.05)
                }
                val matches = repository.searchMedia("an electronic sine wave tone")
                assertEquals(rows.keys, matches.map { it.id }.toSet())
                assertTrue(matches.all { it.score.isFinite() })
                android.util.Log.i("CompressedAudioRag", "real embeddings=3 dims=768 matches=${matches.size} scores=${matches.map { it.score }}")
            }
        } finally {
            dir.deleteRecursively()
        }
        Unit
    }
}
