package com.strukflow.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun isNewerVersion_comparesSemVerCorrectly() {
        assertTrue(VersionComparator.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(VersionComparator.isNewerVersion("1.1.1", "1.1.0"))
        assertTrue(VersionComparator.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(VersionComparator.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(VersionComparator.isNewerVersion("v1.0.9", "1.1.0"))
    }
}
