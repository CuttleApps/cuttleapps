package io.github.shoalapps.shoal

import io.github.shoalapps.shoal.data.Refusal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefusalTest {
    @Test fun knowsWhatAndroidAndPmSay() {
        assertEquals(Refusal.SPACE, Refusal.of("INSTALL_FAILED_INSUFFICIENT_STORAGE: Failed to allocate 90000000 because only 1000 allocatable"))
        assertEquals(Refusal.OTHER_SIGNER, Refusal.of("Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package signatures do not match newer version; ignoring!]"))
        assertEquals(Refusal.OLDER, Refusal.of("Failure [INSTALL_FAILED_VERSION_DOWNGRADE: Downgrade detected]"))
        assertEquals(Refusal.UNSUITED, Refusal.of("INSTALL_FAILED_NO_MATCHING_ABIS: Failed to extract native libraries, res=-113"))
        assertEquals(Refusal.DAMAGED, Refusal.of("INSTALL_PARSE_FAILED_NOT_APK: Failed to parse"))
        assertEquals(Refusal.BLOCKED, Refusal.of("INSTALL_FAILED_VERIFICATION_FAILURE"))
    }

    @Test fun theDeveloperCheckComesBeforeWhatAndroidCallsIt() {
        assertEquals(Refusal.DEVELOPER, Refusal.of(Refusal.failure("STATUS_FAILURE_ABORTED", "INSTALL_FAILED_VERIFICATION_FAILURE", verification = 2)))
        assertEquals(Refusal.UNCHECKED, Refusal.of(Refusal.failure(null, null, verification = 1)))
        assertEquals(Refusal.UNCHECKED, Refusal.of(Refusal.failure(null, null, verification = 0)))
    }

    @Test fun theStatusIsAllThereIsWithoutAMessage() {
        assertEquals(Refusal.BLOCKED, Refusal.of(Refusal.failure("STATUS_FAILURE_BLOCKED", null, null)))
        assertEquals("Install failed", Refusal.failure(null, " ", null))
    }

    @Test fun otherWordsStayAsTheyAre() {
        assertNull(Refusal.of(null))
        for (said in listOf("Cancelled", "Install failed", "Couldn't find a release", "INSTALL_FAILED_INTERNAL_ERROR")) assertEquals(said, Refusal.words(said))
        // Words for a refusal don't lead to another one.
        for (refusal in Refusal.entries) assertEquals(refusal.words, Refusal.words(refusal.words))
    }
}
