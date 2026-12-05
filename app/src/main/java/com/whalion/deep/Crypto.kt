package com.whalion.deep

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object WhaleCrypto {
    private val UTF8 = StandardCharsets.UTF_8

    fun bytes(s: String): ByteArray = s.toByteArray(UTF8)

    fun base64(s: String): ByteArray =
        try { Base64.decode(s, Base64.DEFAULT) } catch (t: Throwable) { ByteArray(0) }

    fun sha256(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        for (p in parts) md.update(p)
        return md.digest()
    }

    fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    /** Mirrors the pipeline's HKDF-domain separation exactly. */
    fun hkdf(master: ByteArray, info: String, length: Int = 32): ByteArray {
        val prk = hmac(bytes("whalion-hkdf-salt"), master)
        val infoBytes = bytes(info)
        val out = ByteArrayOutputStream()
        var t = ByteArray(0)
        var i = 1
        while (out.size() < length) {
            t = hmac(prk, t + infoBytes + byteArrayOf(i.toByte()))
            out.write(t)
            i++
        }
        val all = out.toByteArray()
        return all.copyOf(length)
    }

    fun decrypt(master: ByteArray, promptId: String, encrypted: ByteArray, iv: ByteArray): String? {
        if (encrypted.isEmpty() || iv.isEmpty()) return null
        return try {
            val key = hkdf(master, "prompt:" + promptId)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            cipher.updateAAD(bytes(promptId))
            String(cipher.doFinal(encrypted), UTF8)
        } catch (t: Throwable) {
            null
        }
    }

    fun answerHash(salt: ByteArray, promptId: String, normalized: String): ByteArray =
        sha256(salt, bytes("|"), bytes(promptId), bytes("|"), bytes(normalized))

    fun manifestSignature(master: ByteArray, version: Int, sha256: String): ByteArray {
        val key = hkdf(master, "manifest")
        return hmac(key, bytes(version.toString() + ":" + sha256))
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }
}
