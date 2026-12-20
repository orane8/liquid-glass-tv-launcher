package com.liquidglass.tvlauncher

import com.liquidglass.tvlauncher.ui.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class ReelExtrasTest {
    @Test fun closestKnownFutureEpisode() {
        val data = """{"meta":{"videos":[
            {"season":1,"episode":1,"released":"1970-01-01T00:00:00Z"},
            {"season":1,"episode":3,"released":"1970-01-03T00:00:00Z"},
            {"season":1,"episode":2,"released":"1970-01-02T00:00:00Z"}]}}"""
        assertEquals("S1 E2  ·  in 1d 0h",nextPremiere(data,0)?.label(0))
        assertNull(nextPremiere(data,172800000))
    }
    @Test fun noGuessForIncompleteData() {
        assertNull(nextPremiere("""{"meta":{"videos":[{"season":2,"episode":4,"released":"2030-01-01"}]}}""",0))
        assertNull(nextPremiere("{}",0))
        assertNull(Premiere(1,2,10).label(10))
    }
}
