package com.akheeyy.spendwise

import com.akheeyy.spendwise.update.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {

    @Test fun newerVersions() {
        assertTrue(UpdateManager.isNewer("v0.4.0", "0.3.0"))
        assertTrue(UpdateManager.isNewer("0.4.0", "v0.3.9"))
        assertTrue(UpdateManager.isNewer("1.10.0", "1.9.0"))
        assertTrue(UpdateManager.isNewer("2.0", "1.99.99"))
    }

    @Test fun sameOrOlderIsNotNewer() {
        assertFalse(UpdateManager.isNewer("v0.3.0", "0.3.0"))
        assertFalse(UpdateManager.isNewer("0.3", "0.3.0"))
        assertFalse(UpdateManager.isNewer("0.2.9", "0.3.0"))
    }

    @Test fun tagFromLocationParsing() {
        assertEquals(
            "v1.2.3",
            UpdateManager.tagFromLocation("https://github.com/Akheeyy-Spend-Wise/spendwise-android/releases/tag/v1.2.3")
        )
        assertEquals(
            "v2.0.0",
            UpdateManager.tagFromLocation("https://github.com/o/r/releases/tag/v2.0.0?foo=bar")
        )
        assertEquals(null, UpdateManager.tagFromLocation(null))
        assertEquals(null, UpdateManager.tagFromLocation("https://example.com/nope"))
        assertEquals(null, UpdateManager.tagFromLocation(""))
    }

    @Test fun displayVersionStripsV() {
        assertEquals("1.2.3", UpdateManager.displayVersion("v1.2.3"))
        assertEquals("1.2.3", UpdateManager.displayVersion("1.2.3"))
    }

    @Test fun compareSigns() {
        assertEquals(0, UpdateManager.compareVersions("v1.2.3", "1.2.3"))
        assertEquals(0, UpdateManager.compareVersions("1.2", "1.2.0"))
        assertTrue(UpdateManager.compareVersions("1.0.1", "1.0.0") > 0)
        assertTrue(UpdateManager.compareVersions("0.9.9", "1.0.0") < 0)
        assertTrue(UpdateManager.compareVersions("garbage", "0.0.1") < 0)
    }
}
