package com.senior.scrollstop.data

import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * A ScrollStop Premium licence: `SS1.<payload>.<signature>`, where the payload is
 * `name|plan|expiresAtEpochSeconds` (0 = never) and the signature is ECDSA P-256 over it.
 *
 * Checked entirely offline against the public key below, so Premium needs no internet access.
 * Licences are issued with `tools/make_license.py` and the matching private key, which is kept
 * by the owner and never committed.
 */
data class License(val name: String, val plan: String, val expiresAt: Long) {

    val isLifetime: Boolean get() = expiresAt == 0L

    fun isActive(nowSeconds: Long): Boolean = isLifetime || nowSeconds < expiresAt

    companion object {
        private const val PREFIX = "SS1"

        /** Public half of the ScrollStop licensing key. */
        private const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtkzxHI72bj7h1Ubfksv/VNWtZv3FWfhsdaEytXRLf+M4opNM0Pfwx6nzFbXv3ju8nK6ogQbcyJX5acSMv7r4ag=="

        private val publicKey: PublicKey by lazy { decodePublicKey(PUBLIC_KEY) }

        fun decodePublicKey(base64: String): PublicKey =
            KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(base64)))

        /** The licence in [token] if it's well formed and genuinely signed, otherwise null. */
        fun parse(token: String, key: PublicKey = publicKey): License? = runCatching {
            val parts = token.trim().split('.')
            if (parts.size != 3 || parts[0] != PREFIX) return null
            val payload = Base64.getUrlDecoder().decode(parts[1])
            val signature = Base64.getUrlDecoder().decode(parts[2])
            val verifier = Signature.getInstance("SHA256withECDSA").apply {
                initVerify(key)
                update(payload)
            }
            if (!verifier.verify(signature)) return null
            val (name, plan, expires) = String(payload, Charsets.UTF_8).split('|').takeIf { it.size == 3 } ?: return null
            License(name, plan, expires.toLong())
        }.getOrNull()
    }
}

/** Features that need ScrollStop Premium. */
object Premium {
    const val PRICE = "$4.99 a month"

    fun license(store: BlockerStore): License? = store.licenseToken?.let(License::parse)

    /** A Google Play subscription (Play build) or a valid licence key unlocks Premium. */
    fun isUnlocked(store: BlockerStore, nowSeconds: Long = System.currentTimeMillis() / 1000): Boolean =
        store.playPremium || license(store)?.isActive(nowSeconds) == true
}
