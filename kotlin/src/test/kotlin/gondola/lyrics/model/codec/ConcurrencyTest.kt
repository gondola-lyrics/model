package gondola.lyrics.model.codec

import gondola.lyrics.model.enriched.decodeEnrichedLyric
import gondola.lyrics.model.enriched.encodeEnrichedLyric
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ConcurrencyTest {
    @Test
    fun keepsConcurrentEncodesIndependent() {
        val executor = Executors.newFixedThreadPool(4)
        val barrier = CyclicBarrier(4)
        val lyrics = List(4) { index -> buildLyric().copy(format = ('a' + index).toString().repeat(8192)) }
        val expected = lyrics.map(::encodeEnrichedLyric)
        try {
            val futures = lyrics.mapIndexed { index, lyric ->
                executor.submit {
                    repeat(20) {
                        barrier.await(10, TimeUnit.SECONDS)
                        val bytes = encodeEnrichedLyric(lyric)
                        assertContentEquals(expected[index], bytes)
                        assertEquals(lyric, decodeEnrichedLyric(bytes))
                    }
                }
            }
            futures.forEach { it.get(30, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }
}
