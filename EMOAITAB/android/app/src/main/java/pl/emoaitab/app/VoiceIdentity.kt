package pl.emoaitab.app

object VoiceIdentity {
    @Volatile var personId: String? = null
    @Volatile var name: String? = null
    @Volatile private var observedAt = 0L
    fun set(id: String?, displayName: String?) { personId = id; name = displayName; observedAt = System.currentTimeMillis() }
    fun currentName(): String? = if (System.currentTimeMillis() - observedAt < 30000) name else null
}
