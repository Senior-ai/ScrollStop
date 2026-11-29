package com.senior.scrollstop.data

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseTest {

    private fun keys(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    /** Signs like tools/make_license.py does. */
    private fun issue(keys: KeyPair, payload: String): String {
        val signature = Signature.getInstance("SHA256withECDSA").apply {
            initSign(keys.private)
            update(payload.toByteArray())
        }.sign()
        val b64 = Base64.getUrlEncoder().withoutPadding()
        return "SS1.${b64.encodeToString(payload.toByteArray())}.${b64.encodeToString(signature)}"
    }

    @Test
    fun genuineLifetimeLicenceIsAccepted() {
        val keys = keys()
        val license = License.parse(issue(keys, "Shon|lifetime|0"), keys.public)
        assertEquals(License("Shon", "lifetime", 0), license)
        assertTrue(license!!.isActive(nowSeconds = 4_000_000_000))
    }

    @Test
    fun monthlyLicenceExpires() {
        val keys = keys()
        val license = License.parse(issue(keys, "Dana|monthly|1000"), keys.public)!!
        assertTrue(license.isActive(999))
        assertFalse(license.isActive(1000))
    }

    @Test
    fun licenceSignedWithAnotherKeyIsRejected() {
        assertNull(License.parse(issue(keys(), "Mallory|lifetime|0"), keys().public))
    }

    @Test
    fun editedLicenceIsRejected() {
        val keys = keys()
        val token = issue(keys, "Dana|monthly|1000")
        val forged = token.split('.').let { (prefix, _, sig) ->
            "$prefix.${Base64.getUrlEncoder().withoutPadding().encodeToString("Dana|lifetime|0".toByteArray())}.$sig"
        }
        assertNull(License.parse(forged, keys.public))
    }

    @Test
    fun garbageIsRejectedAndTheBuiltInKeyLoads() {
        listOf("", "SS1", "SS1.a.b", "SS2.x.y", "not a key at all").forEach { assertNull(License.parse(it)) }
    }
}
