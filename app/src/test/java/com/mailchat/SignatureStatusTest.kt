package com.mailchat

import com.mailchat.ui.component.upgradeUnverifiedSignature
import org.junit.Assert.assertEquals
import org.junit.Test

class SignatureStatusTest {

    @Test
    fun signatureUpgradeIsFailClosed() {
        assertEquals(
            "TRUSTED",
            upgradeUnverifiedSignature(true, "UNVERIFIED", 200L, 100L)
        )
        assertEquals(
            "UNVERIFIED",
            upgradeUnverifiedSignature(true, "UNVERIFIED", 50L, 100L)
        )
        assertEquals(
            "UNVERIFIED",
            upgradeUnverifiedSignature(false, "UNVERIFIED", 200L, 100L)
        )
        assertEquals(
            "VERIFIED",
            upgradeUnverifiedSignature(true, "VERIFIED", 200L, 100L)
        )
        assertEquals(
            "UNVERIFIED",
            upgradeUnverifiedSignature(true, "UNVERIFIED", 200L, null)
        )
    }
}
