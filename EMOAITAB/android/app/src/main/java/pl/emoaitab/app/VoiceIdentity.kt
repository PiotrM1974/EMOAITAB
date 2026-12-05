package pl.emoaitab.app

object VoiceIdentity {
    @Volatile var personId: String? = null
    @Volatile var name: String? = null
    @Volatile private var tooShort = false
    fun sampleTooShort() = tooShort && android.os.SystemClock.elapsedRealtime() - observedAt < 30000
    @Volatile private var observedAt = 0L
    @Synchronized fun set(id: String?, displayName: String?, shortSample: Boolean = false) { tooShort = shortSample; personId = id; name = displayName; observedAt = android.os.SystemClock.elapsedRealtime() }
    @Synchronized fun current(): ConversationFace.Person? {
        val id = ConversationIdentityPolicy.speaker(personId, android.os.SystemClock.elapsedRealtime() - observedAt < 30000) ?: return null
        return name?.let { ConversationFace.Person(id, it) }
    }
    fun currentName(): String? = current()?.name
}
