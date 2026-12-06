package io.github.unknownkade.notificationstorage.capture

import java.security.MessageDigest

/** Hash of the visible content of a notification, used to drop repeated identical updates. */
object ContentHash {
    fun of(
        title: String?,
        text: String?,
        bigText: String?,
        subText: String?,
        messagesJson: String?,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        for (part in listOf(title, text, bigText, subText, messagesJson)) {
            // Length-prefix each part, and mark null apart from "", so different splits
            // of the same characters can't collide.
            if (part == null) {
                digest.update("N;".toByteArray())
            } else {
                val bytes = part.toByteArray(Charsets.UTF_8)
                digest.update("${bytes.size}:".toByteArray())
                digest.update(bytes)
                digest.update(";".toByteArray())
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
