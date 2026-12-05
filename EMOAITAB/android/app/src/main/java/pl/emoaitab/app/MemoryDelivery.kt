package pl.emoaitab.app

/** One recipient offered a message; no content is disclosed before a spoken confirmation. */
object MemoryDelivery {
    @Volatile var personId: String? = null
    @Volatile var offeredUntil = 0L
    @Volatile var consent = false
    @Volatile private var visibleId: String? = null
    @Volatile private var seenAt = 0L
    fun seen(id: String?) {
        if (id != visibleId) { consent = false; personId = null; offeredUntil = 0 }
        visibleId = id; seenAt = System.currentTimeMillis()
    }
    fun offer(id: String) { personId = id; consent = false; offeredUntil = System.currentTimeMillis() + 120000 }
    fun confirm(text: String) {
        if (VoiceIdentity.current()?.id != personId || personId == null) { consent = false; return }
        consent = System.currentTimeMillis() < offeredUntil && Regex("^(tak[.!]?|(?:tak[, ]+)?(?:odczytaj|przeczytaj)( wiadomości)?[.!]?)$", RegexOption.IGNORE_CASE).matches(text.trim())
    }
    fun authorized(id: String) = ConversationFace.active && consent && id == personId && ConversationIdentityPolicy.canReadPrivate(VoiceIdentity.current()?.id, visibleId, id) && System.currentTimeMillis() < offeredUntil && System.currentTimeMillis() - seenAt < 5000
}
