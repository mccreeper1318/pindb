package org.pindb.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VersionTest {
    @Test
    void acceptsSupportedTagPrefixes() {
        assertEquals("0.1", Version.parse("0.1").normalized());
        assertEquals("0.1", Version.parse("v0.1").normalized());
        assertEquals("0.1", Version.parse("v.0.1").normalized());
        assertEquals("1.3.65", Version.parse("1.3.65").normalized());
        assertEquals("0.3.1.1", Version.parse("0.3.1.1").normalized());
    }

    @Test
    void comparesNumericPartsNumerically() {
        assertTrue(Version.parse("0.10").compareTo(Version.parse("0.9")) > 0);
        assertEquals(0, Version.parse("1.2").compareTo(Version.parse("1.2.0")));
        assertTrue(Version.parse("0.3.1.1").compareTo(Version.parse("0.3.1")) > 0);
        assertTrue(Version.parse("0.3.1.1").compareTo(Version.parse("0.3.2")) < 0);
    }

    @Test
    void stableReleaseIsNewerThanPrerelease() {
        assertTrue(Version.parse("0.2").compareTo(Version.parse("0.2-beta.1")) > 0);
        assertTrue(Version.parse("0.2-beta.2").compareTo(Version.parse("0.2-beta.1")) > 0);
    }

    @Test
    void testInstallersSortBetweenOfficialReleases() {
        for (String[] chain : new String[][] {
                {"0.5.0-beta.4", "0.5.0-beta.4.test.1", "0.5.0-beta.4.test.2", "0.5.0-beta.5"},
                {"0.5.0-beta.5", "0.5.0-beta.5.test.1", "0.5.0-beta.5.test.999", "0.5.0-beta.6"},
                {"0.5.0-beta.6", "0.5.0-beta.6.test.1", "0.5.0-beta.6.test.2", "0.5.0-beta.7"},
                {"0.5.0-beta.6", "0.5.0-beta.6.test.9", "0.5.0-beta.6.test.10", "0.5.0-rc.1"},
                {"0.5.0-rc.1", "0.5.0-rc.1.test.1", "0.5.0-rc.1.test.2", "0.5.0"},
                {"0.5.0", "0.5.0.1-alpha.0.test.1", "0.5.0.1-alpha.0.test.2", "0.5.0.1"},
                {"0.5.0.99", "0.5.1-alpha.0.test.1", "0.5.1-alpha.0.test.2", "0.5.1-alpha.1"},
                {"0.5.0-beta.6", "0.5.0-rc.0.test.1", "0.5.0-rc.0.test.2", "0.5.0-rc.1"},
                {"0.5.0-rc.1", "0.5.0-rc.2147483647.test.1", "0.5.0-rc.2147483647.test.999", "0.5.0"},
                {"0.5.0", "0.5.0.1-rc.2147483647.test.1", "0.5.0.1-rc.2147483647.test.2", "0.5.0.1"}
        }) {
            for (int i = 1; i < chain.length; i++) {
                assertTrue(Version.parse(chain[i-1]).compareTo(Version.parse(chain[i])) < 0);
            }
            assertTrue(Version.parse(chain[1]).isInternalBuild());
            assertFalse(Version.parse(chain[3]).isInternalBuild());
        }
    }

    @Test
    void rejectsInvalidVersions() {
        assertThrows(IllegalArgumentException.class, () -> Version.parse("version 0.1"));
        assertThrows(IllegalArgumentException.class, () -> Version.parse("0"));
        assertThrows(IllegalArgumentException.class, () -> Version.parse("0.x"));
    }
}
