package com.liquidglass.tvlauncher

import com.liquidglass.tvlauncher.data.artworkFileName
import com.liquidglass.tvlauncher.logic.*
import org.junit.Assert.*
import org.junit.Test

class ReelProgressTest {
    @Test fun longArtworkKeysKeepTheirUniqueSuffix() {
        val base = "https://example.com/" + "x".repeat(110)
        assertNotEquals(artworkFileName(base+"1"),artworkFileName(base+"2"))
        assertEquals(artworkFileName(base),artworkFileName(base))
    }

    @Test fun timeRequiresRealUnfinishedPlayback() {
        assertNull(remainingPlaybackMs(-1,0))
        assertNull(remainingPlaybackMs(90000,0))
        assertNull(remainingPlaybackMs(90000,91000))
        assertEquals(49001L,remainingPlaybackMs(90000,40999))
        assertEquals(0f,LocalPlay("a","Movie","2024","",0,"City",123).asContinue().progress,0f)
    }

    @Test fun freshPlaybackBeatsLocalHistoryWithoutCombiningEpisodes() {
        val local = Catalog.nightAgent.copy(id="local",programTable="local",
            subtitle="S2 · E4 · 19m left",engagement=100,progress=0f)
        val real = local.copy(id="watch",programTable="watch",subtitle="S2 · E4 · 9m left",
            engagement=95,remainingMs=540000,progress=.75f)
        val next = real.copy(id="next",subtitle="S2 · E5 · 9m left")
        val merged = mergeRealContinue(listOf(local),listOf(real,next))
        assertEquals(listOf("watch","next"),merged.map { it.id })
        assertEquals(540000L,merged.first().remainingMs)
        assertEquals(100L,merged.first().engagement)
        assertFalse(sameContinue(real,real.copy(imdbId="tt9999999")))
    }
}
