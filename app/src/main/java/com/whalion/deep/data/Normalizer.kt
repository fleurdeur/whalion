package com.whalion.deep.data

import com.whalion.deep.WhaleCrypto
import java.text.Normalizer as JavaNormalizer
import java.util.Locale

object Normalizer {
    private val marks = Regex("\\p{M}+")
    private val apostrophes = Regex("['\\u2019]")
    private val nonAlnum = Regex("[^a-z0-9]+")
    private val spaces = Regex("\\s+")

    fun normalize(raw: String): String {
        var s = JavaNormalizer.normalize(raw, JavaNormalizer.Form.NFKD)
        s = marks.replace(s, "")
        s = s.lowercase(Locale.ROOT)
        s = s.replace("&", " and ")
        s = apostrophes.replace(s, "")
        s = nonAlnum.replace(s, " ")
        s = spaces.replace(s, " ").trim()
        if (s.startsWith("the ")) s = s.substring(4)
        return s
    }

    fun hash(salt: ByteArray, promptId: String, raw: String): ByteArray =
        WhaleCrypto.answerHash(salt, promptId, normalize(raw))
}
