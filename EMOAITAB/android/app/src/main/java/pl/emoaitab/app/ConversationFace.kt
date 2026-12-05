package pl.emoaitab.app

import android.content.Context
import android.content.Intent
import android.os.SystemClock

/** A face belongs only to the current conversation, never to idle door traffic. */
object ConversationFace {
    data class Person(val id: String, val name: String)
    @Volatile var active = false; private set
    @Volatile var epoch = 0L; private set
    @Volatile var startedAt = 0L; private set
    private var person: Person? = null
    private var seenAt = 0L
    private var measured = false
    private val offered = mutableSetOf<String>()
    @Synchronized fun begin(): Long {
        if (!active) {
            epoch++; active = true; startedAt = SystemClock.elapsedRealtime()
            person = null; measured = false; offered.clear(); MemoryDelivery.seen(null)
            android.util.Log.i("IskraTiming", "conversation_start session=$epoch")
        }
        return epoch
    }
    @Synchronized fun end(context: Context) {
        active = false; person = null; offered.clear(); MemoryDelivery.seen(null)
        context.stopService(Intent(context, DoorPresenceService::class.java))
    }
    @Synchronized fun observe(generation: Long, id: String?, name: String) {
        if (!active || generation != epoch) return
        person = id?.let { Person(it, name) }; seenAt = SystemClock.elapsedRealtime()
        MemoryDelivery.seen(id)
        if (id != null && !measured) {
            measured = true
            android.util.Log.i("IskraTiming", "face_confirmed session=$epoch wake_to_face_ms=${seenAt-startedAt}")
        }
    }
    @Synchronized fun current(): Person? = person.takeIf { active && SystemClock.elapsedRealtime()-seenAt < 5000 }
    @Synchronized fun contextReady(): Person? = current().also {
        android.util.Log.i("IskraTiming", "ai_context session=$epoch face_known=${it != null} wake_to_context_ms=${SystemClock.elapsedRealtime()-startedAt}")
    }
    @Synchronized fun needsOffer(id: String) = active && id !in offered
    @Synchronized fun offered(id: String) { if (ConversationIdentityPolicy.canReadPrivate(VoiceIdentity.current()?.id, current()?.id, id)) { offered.add(id); MemoryDelivery.offer(id) } }
}
