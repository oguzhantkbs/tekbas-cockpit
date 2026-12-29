package com.example

import com.example.auto.TekbasMediaCatalog
import com.example.data.MediaTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TekbasMediaCatalogTest {

    @Test
    fun `builtInTracks is empty so no fixed short tracks appear`() {
        val tracks = TekbasMediaCatalog.builtInTracks()
        assertTrue(tracks.isEmpty())
    }

    @Test
    fun `buildRootItem is browsable and non-playable`() {
        val root = TekbasMediaCatalog.buildRootItem()
        assertEquals(TekbasMediaCatalog.ROOT_ID, root.mediaId)
        assertEquals(true, root.mediaMetadata.isBrowsable)
        assertEquals(false, root.mediaMetadata.isPlayable)
    }

    @Test
    fun `filterForSearch matches Turkish characters and falls back cleanly`() {
        val sampleTracks = listOf(
            MediaTrack(id = "u1", title = "Şehir Yolculuğu", artist = "Sanatçı A", sourceLabel = "Yerel Dosya", durationMs = 180_000L),
            MediaTrack(id = "u2", title = "Deniz Esintisi", artist = "Sanatçı B", sourceLabel = "Yerel Dosya", durationMs = 210_000L)
        )
        val matched = TekbasMediaCatalog.filterForSearch(sampleTracks, "şehir")
        assertEquals(1, matched.size)
        assertEquals("u1", matched.first().id)

        val fallback = TekbasMediaCatalog.filterForSearch(sampleTracks, "bulunmayan_parca")
        assertFalse(fallback.isEmpty())
        assertEquals(sampleTracks.size, fallback.size)
    }
}
