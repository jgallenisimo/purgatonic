package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test fun comparaVersions() {
        assertTrue(Updates.isNewer("4.4", "4.3"))
        assertTrue(Updates.isNewer("4.10", "4.9"))
        assertTrue(Updates.isNewer("5.0", "4.12"))
        assertFalse(Updates.isNewer("4.3", "4.3"))
        assertFalse(Updates.isNewer("4.2", "4.3"))
        assertFalse(Updates.isNewer("4.3.0", "4.3"))
    }

    @Test fun llegeixEtiqueta() {
        assertEquals("4.4", Updates.versionFromLocation("https://github.com/jgallenisimo/purgatonic/releases/tag/v4.4"))
        assertEquals("4.10", Updates.versionFromLocation("https://github.com/jgallenisimo/purgatonic/releases/tag/4.10/"))
        assertNull(Updates.versionFromLocation("https://github.com/jgallenisimo/purgatonic/releases"))
        assertNull(Updates.versionFromLocation(null))
    }
}
