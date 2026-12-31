package com.gamey.offline.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun normalizeStripsPrefixAndMetadata() {
        assertEquals("1.2.3", VersionComparator.normalize("v1.2.3"))
        assertEquals("1.2.3", VersionComparator.normalize("V1.2.3-beta.1"))
        assertEquals("0.1.0", VersionComparator.normalize(" 0.1.0+build5 "))
    }

    @Test
    fun detectsNewerVersionsAcrossSegments() {
        assertTrue(VersionComparator.isNewerVersion("v0.2.0", "0.1.0"))
        assertTrue(VersionComparator.isNewerVersion("v1.0.0", "0.9.9"))
        assertTrue(VersionComparator.isNewerVersion("v1.10.0", "1.2.0"))
        assertTrue(VersionComparator.isNewerVersion("v1.0.1", "1.0"))
    }

    @Test
    fun returnsFalseForSameOrOlderVersions() {
        assertFalse(VersionComparator.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(VersionComparator.isNewerVersion("1.0", "1.0.0"))
        assertFalse(VersionComparator.isNewerVersion("v0.1.0", "1.0.0"))
        assertFalse(VersionComparator.isNewerVersion("", "1.0.0"))
    }
}
