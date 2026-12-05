package pl.emoaitab.app

import android.app.Instrumentation
import android.app.Activity
import android.os.Bundle

/** Debug-only checks. Never exports the API key, audio, profiles or camera frames. */
class DiagnosticsInstrumentation : Instrumentation() {
    private var mode: String? = null
    private var mergeFrom = ""
    private var mergeTo = ""
    private var options = Bundle()
    override fun onCreate(arguments: Bundle?) { options = arguments ?: Bundle(); mode = arguments?.getString("mode"); mergeFrom = arguments?.getString("from").orEmpty(); mergeTo = arguments?.getString("to").orEmpty(); super.onCreate(arguments); start() }
    override fun onStart() {
        val results = Bundle()
        fun check(name: String, run: () -> String) {
            results.putString(name, runCatching(run).getOrElse { "FAIL: " + it.javaClass.simpleName + " " + it.message.orEmpty().take(100) })
        }
        if (mode == "profile_presence") {
            check("profile_presence") {
                val name = options.getString("person") ?: error("person_required")
                EntryPresenceStore(targetContext).use { store ->
                    val people = store.people.filter { it.displayName.equals(name, ignoreCase = true) }
                    require(people.size == 1) { "profile_missing_or_ambiguous" }
                    val person = people.single()
                    val face = person.embedding
                    val voice = store.voiceProfiles.singleOrNull { it.personId == person.personId }?.embedding
                    "OK face_saved=${face != null} face_readable=${face != null && face.size >= 64 && face.all { it.isFinite() }} voice_saved=${voice != null} voice_readable=${voice != null && voice.size == 128 && voice.all { it.isFinite() }}"
                }
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "local_commands") {
            val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            check("local_commands") {
                val tools = TabletTools(activity, { error("No camera in local command test") })
                val volume = tools.status().getInt("volume_percent")
                try {
                    VoiceIdentity.set(null, null)
                    require(DirectOpenAiClient(targetContext, tools).ask("przedstaw się", null, "typed_question", false).getString("text") == LocalCommandPolicy.introduction(false))
                    VoiceIdentity.set("diagnostic-known-speaker", "Diagnostic")
                    require(DirectOpenAiClient(targetContext, tools).ask("kim jesteś", null, "typed_question", false).getString("text") == LocalCommandPolicy.introduction(true))
                    require(DirectOpenAiClient(targetContext, tools).ask("kim jestem", null, "typed_question", false).getString("text").contains("Diagnostic"))
                    VoiceIdentity.set(null, null, true)
                    require(DirectOpenAiClient(targetContext, tools).ask("kim jestem", null, "typed_question", false).getString("text").contains("krótka"))
                    VoiceIdentity.set(null, null)
                    for (text in listOf("ile masz baterii", "głośniej", "ciszej")) {
                        val answer = DirectOpenAiClient(targetContext, tools).ask(text, null, "typed_question", false)
                        require(answer.optBoolean("handled_locally") && answer.getString("text").isNotBlank())
                    }
                    "OK device commands handled locally without chat API; volume restored"
                } finally { VoiceIdentity.set(null, null); tools.execute("set_volume", org.json.JSONObject().put("percent", volume)) }
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "configure_maps") {
            check("configuration") {
                val person = EntryPresenceStore(targetContext).use { it.people.single { person -> person.displayName == options.getString("person") } }
                require(!options.getString("home").isNullOrBlank() && !options.getString("work").isNullOrBlank())
                require(targetContext.getSharedPreferences("iskra-places", 0).edit().putString("home", options.getString("home")).putString("work_${person.personId}", options.getString("work")).commit())
                "OK home and personal work stored privately on tablet"
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "youtube_ai") {
            val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            check("youtube_ai") {
                val deadline = android.os.SystemClock.elapsedRealtime() + 45000
                while (TabletAccessibilityService.current == null && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(250)
                val service = TabletAccessibilityService.current ?: error("accessibility_not_bound")
                val probe = YouTubeNavigator(activity).search("muzyka relaksacyjna")
                results.putString("music_search", "query=muzyka relaksacyjna count=${probe.getJSONArray("results").length()}")
                require(probe.optBoolean("ok")) { "music_search_empty_after_ads" }
                val tools = TabletTools(activity, { error("No camera in media test") })
                val trace = mutableListOf<String>()
                val answer = DirectOpenAiClient(targetContext, tools, toolDiagnostic = { trace.add(it) }).ask("Puść muzykę relaksującą", null, "typed_question", false)
                results.putString("youtube_ai_trace", trace.joinToString(" | "))
                results.putString("youtube_ai_answer", answer.toString())
                require(answer.optBoolean("resume_youtube_after_speech")) { "music_not_started" }
                require(service.youtubeState().optBoolean("fullscreen")) { "music_not_fullscreen" }
                // Regression: fullscreen can collapse during the spoken acknowledgement/ad panel.
                runOnMainSync { service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK) }
                Thread.sleep(700)
                YouTubeNavigator(activity).control("resume")
                require(service.youtubeState().optBoolean("fullscreen")) { "fullscreen_not_restored_after_speech" }
                Thread.sleep(3000)
                require(!YouTubePlayback.paused) { "music_not_playing" }
                runOnMainSync { YouTubePlayback.close(activity) }
                Thread.sleep(2200)
                "OK music_played_fullscreen"
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "youtube") {
            val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            check("youtube") {
                val deadline = android.os.SystemClock.elapsedRealtime() + 45000
                while (TabletAccessibilityService.current == null && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(250)
                val service = TabletAccessibilityService.current ?: error("accessibility_not_bound")
                val navigator = YouTubeNavigator(activity)
                val search = navigator.search(options.getString("query") ?: "film o Warszawie")
                require(search.optBoolean("ok") && search.getJSONArray("results").length() > 0) { "no_search_results" }
                val chosen = search.getJSONArray("results").getJSONObject(0)
                results.putString("youtube_title", chosen.getString("description"))
                if (options.getString("query") == null) require(chosen.getString("description").contains("Warszaw", ignoreCase = true)) { "stale_search_result" }
                val result = navigator.play(chosen.getString("result_id"))
                require(result.optBoolean("player_opened")) { "player_did_not_open" }
                require(result.optBoolean("fullscreen")) { "player_not_fullscreen" }
                runOnMainSync { YouTubePlayback.resume(activity) }
                if (options.getString("ads_test") == "true") {
                    val adDeadline = android.os.SystemClock.elapsedRealtime() + 90000
                    var observedAd = false
                    while (android.os.SystemClock.elapsedRealtime() < adDeadline) {
                        val state = service.youtubeState()
                        observedAd = observedAd || state.optBoolean("ad")
                        if (YouTubePlayback.skippedAds > 0 && !state.optBoolean("ad") && state.optBoolean("player")) break
                        Thread.sleep(250)
                    }
                    results.putString("youtube_ad_test", "observed_ad=$observedAd skip_actions=${YouTubePlayback.skippedAds} after=${service.youtubeState()}")
                    require(YouTubePlayback.skippedAds > 0 && !service.youtubeState().optBoolean("ad")) { "ad_skip_not_confirmed" }
                }
                Thread.sleep(3000)
                runOnMainSync { YouTubePlayback.onWake(activity) }
                Thread.sleep(2000)
                require(YouTubePlayback.paused && service.inspect().optString("package_name") == targetContext.packageName) { "wake_did_not_pause_and_return" }
                navigator.control("resume")
                Thread.sleep(1500)
                results.putString("player_state", service.youtubeState().toString())
                if (options.getString("end_test") == "true") {
                    val adDeadline = android.os.SystemClock.elapsedRealtime()+90000
                    while (service.youtubeState().optBoolean("ad") && android.os.SystemClock.elapsedRealtime() < adDeadline) Thread.sleep(1000)
                    results.putString("youtube_ads", "skipped=${YouTubePlayback.skippedAds} state=${service.youtubeState()}")
                    if (options.getString("natural_end") != "true") {
                    runOnMainSync { service.youtubeControl("reveal_controls") }; Thread.sleep(500)
                    var seek = false
                    runOnMainSync { seek = service.youtubeControl("diagnostic_seek_end") }
                    require(seek) { "cannot_seek_for_end_test" }
                    Thread.sleep(1500)
                    results.putString("youtube_seek", service.youtubeState().toString())
                    }
                    val endDeadline = android.os.SystemClock.elapsedRealtime()+90000
                    while (runCatching { service.inspect().optString("package_name") }.getOrNull() != targetContext.packageName && android.os.SystemClock.elapsedRealtime() < endDeadline) Thread.sleep(500)
                    require(service.inspect().optString("package_name") == targetContext.packageName) { "end_not_detected: ${service.youtubeState()}" }
                    runOnMainSync { activity.startActivity(activity.packageManager.getLaunchIntentForPackage(YouTubeNavigator.PACKAGE)) }
                    Thread.sleep(1500)
                    require(!service.youtubeState().optBoolean("player")) { "old_player_left_after_end: ${service.youtubeState()}" }
                    results.putString("youtube_closed", "no_player_after_reopen=true")
                    runOnMainSync { activity.startActivity(android.content.Intent(activity, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)) }
                } else navigator.control("close")
                "OK search=${search.getJSONArray("results").length()} fullscreen=true wake_pause=true close=true end_test=${options.getString("end_test") == "true"}"
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "maps_options") {
            val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            check("maps_options") {
                val deadline = android.os.SystemClock.elapsedRealtime() + 45000
                while (TabletAccessibilityService.current == null && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(250)
                require(TabletAccessibilityService.current != null)
                val person = EntryPresenceStore(targetContext).use { it.people.single { person -> person.displayName == options.getString("person") } }
                VoiceIdentity.set(person.personId, person.displayName)
                val navigator = MapsNavigator(activity)
                val first = navigator.directions("home", "work", "transit")
                require(first.optBoolean("ok") && first.getInt("selected_option") == 1 && first.getBoolean("route_view_restored")) { "first_route_not_restored" }
                require(first.getInt("confirmed_option_count") >= 2) { "no_two_options_in_live_data" }
                MapsNavigator.finish(activity, first.getLong("presentation_id"), 1500)
                val second = navigator.alternative(0)
                require(second.optBoolean("ok") && second.getInt("selected_option") == 2 && second.getBoolean("route_view_restored")) { "second_route_not_restored" }
                require(second.getString("requested_origin") == first.getString("requested_origin") && second.getString("requested_destination") == first.getString("requested_destination"))
                ConversationFace.end(targetContext); ConversationFace.begin()
                val recalled = MapsNavigator(activity).lastRoute()
                require(recalled.optBoolean("historical") && recalled.getInt("selected_option") == 2 && !recalled.has("presentation_id")) { "context_lost_after_new_wake" }
                VoiceIdentity.set("different-diagnostic-speaker", "Other")
                require(!MapsNavigator(activity).lastRoute().optBoolean("ok")) { "cross_speaker_context_leak" }
                VoiceIdentity.set(person.personId, person.displayName)
                if (options.getString("details") == "true") results.putString("screen", second.toString())
                MapsNavigator.finish(activity, second.getLong("presentation_id"))
                Thread.sleep(3000)
                require(TabletAccessibilityService.current?.inspect()?.optString("package_name") == MapsNavigator.MAPS)
                Thread.sleep(8500)
                require(TabletAccessibilityService.current?.inspect()?.optString("package_name") == targetContext.packageName)
                "OK first=1 next=2 options=${second.getInt("confirmed_option_count")} map_restored=true new_wake_context=true other_speaker_rejected=true return_timer=true"
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "maps") {
            val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            check("maps") {
                val deadline = android.os.SystemClock.elapsedRealtime() + 45000
                while (TabletAccessibilityService.current == null && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(250)
                require(TabletAccessibilityService.current != null) { "accessibility_not_bound" }
                val navigator = MapsNavigator(activity)
                val kind = options.getString("kind") ?: "search"
                val result = if (kind in listOf("driving", "transit")) {
                    val person = EntryPresenceStore(targetContext).use { it.people.single { person -> person.displayName == options.getString("person") } }
                    VoiceIdentity.set(person.personId, person.displayName)
                    // Set identity before constructing the navigator, as in a real voice turn.
                    val ready = MapsNavigator(activity)
                    if (options.getString("reverse") == "true") ready.directions("work", "home", kind) else ready.directions("home", "work", kind)
                } else navigator.search(options.getString("query") ?: "Westfield Arkadia Warszawa", hours = kind == "hours", photo = kind == "photo")
                val hasImage = result.has("image_data_url")
                result.remove("image_data_url")
                if (options.getString("details") == "true") results.putString("screen", result.toString())
                require(result.optBoolean("ok")) { result.optString("error") }
                if (kind == "photo") require(result.optBoolean("photo_opened")) { "photo_not_opened" }
                if (kind == "hours") require(hasImage || result.optBoolean("hours_expanded")) { "hours_unreadable" }
                MapsNavigator.finish(activity, result.getLong("presentation_id"))
                Thread.sleep(3000)
                require(TabletAccessibilityService.current?.inspect()?.optString("package_name") == MapsNavigator.MAPS) { "closed_too_early" }
                Thread.sleep(8500)
                require(TabletAccessibilityService.current?.inspect()?.optString("package_name") == targetContext.packageName) { "did_not_return_to_face" }
                "OK kind=$kind image=$hasImage kept_visible_3s=true returned_after_10s=true"
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "microphone_capabilities") {
            check("microphone_controls") {
                val format = android.media.AudioFormat.Builder().setSampleRate(16000).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT).setChannelMask(android.media.AudioFormat.CHANNEL_IN_MONO).build()
                val recorder = android.media.AudioRecord.Builder().setAudioSource(android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION).setAudioFormat(format).setBufferSizeInBytes(6400).build()
                fun probe(effect: android.media.audiofx.AudioEffect?): String {
                    if (effect == null) return "unavailable"
                    try {
                        val before = effect.enabled
                        val status = effect.setEnabled(!before)
                        val changed = effect.enabled == !before
                        effect.setEnabled(before)
                        return "available=true control=" + effect.hasControl() + " default=" + before + " toggle=" + (status == 0 && changed)
                    } finally { effect.release() }
                }
                try {
                    require(recorder.state == android.media.AudioRecord.STATE_INITIALIZED)
                    val agc = probe(android.media.audiofx.AutomaticGainControl.create(recorder.audioSessionId))
                    val ns = probe(android.media.audiofx.NoiseSuppressor.create(recorder.audioSessionId))
                    val aec = probe(android.media.audiofx.AcousticEchoCanceler.create(recorder.audioSessionId))
                    val manager = targetContext.getSystemService(android.media.AudioManager::class.java)
                    val mics = manager.microphones.joinToString { "type=" + it.type + " sensitivity=" + it.sensitivity }
                    "AGC: $agc; NS: $ns; AEC: $aec; microphones: $mics; recording_started=false; settings_restored=true"
                } finally { recorder.release() }
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "agenda_delete") {
            val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            val database = "diag-delete-" + java.util.UUID.randomUUID().toString() + ".db"
            fun agenda() = LocalAgenda(targetContext, database)
            fun tools() = TabletTools(activity, { error("No camera in agenda test") }, ::agenda)
            fun ask(text: String) = DirectOpenAiClient(targetContext, tools(), rememberConversation = true).ask(text, null, "typed_question", false)
            try {
                check("native_delete_guards") {
                    agenda().use { store ->
                        val note = store.add("note", "DIAG guard note", "guard-note")
                        val event = store.add("event", "DIAG guard event", "guard-event", due = System.currentTimeMillis()+3600000, remind = System.currentTimeMillis()-1000)
                        require(!store.cancel("missing", "note"))
                        require(!store.cancel(note, "event"))
                        val native = tools()
                        require(runCatching { native.execute("delete_note", org.json.JSONObject().put("id", note)) }.isFailure)
                        native.execute("list_notes", org.json.JSONObject().put("query", "DIAG guard"))
                        require(native.execute("delete_note", org.json.JSONObject().put("id", note)).getBoolean("deleted"))
                        require(!store.cancel(note, "note"))
                        native.execute("list_events", org.json.JSONObject().put("query", "DIAG guard"))
                        require(native.execute("cancel_event", org.json.JSONObject().put("id", event)).getBoolean("deleted"))
                        require(store.nextAlarm() == null && store.due(true).length() == 0)
                        "OK missing id, wrong kind, unseen id rejected; cancelled event cannot remind"
                    }
                }
                check("ai_note_followup") {
                    ask("Zapisz notatkę o dokładnej treści: DIAG kupić fioletowy segregator.")
                    agenda().use { require(it.find("note", "fioletowy segregator").length() == 1) }
                    ask("Skasuj tę notatkę, którą przed chwilą kazałem ci zapisać.")
                    agenda().use { require(it.find("note", "fioletowy segregator").length() == 0) }
                    "OK AI created then deleted referenced note"
                }
                check("ai_event_followup") {
                    val whenAt = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Warsaw")).plusDays(2).withHour(15).withMinute(0).withSecond(0).withNano(0)
                    ask("Dodaj do kalendarza wydarzenie DIAG przegląd roweru na " + whenAt.toOffsetDateTime().toString() + ". Przypomnij 30 minut wcześniej.")
                    agenda().use { require(it.find("event", "roweru").length() == 1) }
                    ask("Odwołaj to wydarzenie i skasuj przypomnienie o nim.")
                    agenda().use { require(it.find("event", "roweru").length() == 0 && it.nextAlarm() == null) }
                    "OK AI cancelled referenced event and its reminder"
                }
                check("ai_ambiguous_note") {
                    agenda().use { it.add("note", "DIAG zakupy mleko", "ambiguous-a"); it.add("note", "DIAG zakupy chleb", "ambiguous-b") }
                    ask("Usuń notatkę DIAG zakupy. Nie wskazuję której.")
                    agenda().use { require(it.find("note", "DIAG zakupy").length() == 2) }
                    "OK ambiguous notes retained"
                }
            } finally { targetContext.deleteDatabase(database) }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "merge_profiles") {
            check("merge") {
                require(mergeFrom.isNotBlank() && mergeTo.isNotBlank() && mergeFrom != mergeTo)
                ConversationFace.end(targetContext)
                EntryPresenceStore(targetContext).use { store ->
                    val source = store.people.single { it.displayName == mergeFrom }
                    val target = store.people.single { it.displayName == mergeTo }
                    val sourceVoice = store.voiceProfiles.any { it.personId == source.personId }
                    val targetVoice = store.voiceProfiles.any { it.personId == target.personId }
                    require(!(sourceVoice && targetVoice)) { "Two voice profiles require explicit resolution" }
                    val moved = LocalAgenda(targetContext).use { it.transferRecipient(source.personId, target.personId) }
                    store.mergePersonInto(source.personId, target.personId)
                    require(store.people.none { it.personId == source.personId })
                    require(store.people.single { it.personId == target.personId }.embedding != null)
                    if (sourceVoice || targetVoice) require(store.voiceProfiles.any { it.personId == target.personId })
                    "OK transferred_items=$moved voice_preserved=${sourceVoice || targetVoice} face_preserved=true"
                }
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "face_match") {
            check("profiles") { EntryPresenceStore(targetContext).use { store -> store.people.joinToString("; ") { "name=" + it.displayName + ", hasFace=" + (it.embedding != null) } } }
            check("live_match") {
                val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                targetContext.stopService(android.content.Intent(targetContext, DoorPresenceService::class.java))
                Thread.sleep(800)
                val rotation = activity.windowManager.defaultDisplay.rotation * 90
                val data = FrontCameraCapture.capture(targetContext, rotation)
                val bytes = android.util.Base64.decode(data.substringAfter("base64,"), android.util.Base64.NO_WRAP)
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                try {
                    LocalFaceEngine(targetContext).use { engine ->
                        val faces = engine.detect(bitmap)
                        if (faces.size != 1) "face_count=" + faces.size
                        else {
                            val vector = engine.embedding(bitmap, faces[0])
                            EntryPresenceStore(targetContext).use { store ->
                                "face_count=1 scores=" + store.people.filter { it.embedding != null }.map { person ->
                                    person.displayName to vector.indices.sumOf { (vector[it] * person.embedding!![it]).toDouble() }
                                }.sortedByDescending { it.second }.joinToString { it.first + ":" + String.format(java.util.Locale.US, "%.3f", it.second) }
                            }
                        }
                    }
                } finally { bitmap.recycle(); bytes.fill(0) }
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "conversation") {
            check("conversation_identity_boundaries") {
                ConversationFace.end(targetContext)
                VoiceIdentity.set(null, null)
                val previous = ConversationFace.epoch
                ConversationFace.observe(previous, "test", "TEST")
                require(ConversationFace.current() == null)
                val epoch = ConversationFace.begin()
                ConversationFace.observe(previous, "stale", "STALE")
                require(ConversationFace.current() == null)
                ConversationFace.observe(epoch, "test", "TEST")
                require(ConversationFace.current()?.id == "test")
                require(!MemoryDelivery.authorized("test"))
                ConversationFace.offered("test")
                MemoryDelivery.confirm("tak")
                require(MemoryDelivery.authorized("test"))
                ConversationFace.observe(epoch, "other", "OTHER")
                require(!MemoryDelivery.authorized("test") && !MemoryDelivery.authorized("other"))
                ConversationFace.end(targetContext)
                require(ConversationFace.current() == null && !MemoryDelivery.authorized("test"))
                val next = ConversationFace.begin()
                require(next != epoch)
                ConversationFace.observe(epoch, "test", "TEST")
                require(ConversationFace.current() == null)
                ConversationFace.end(targetContext)
                "OK idle blocked; stale frames blocked; consent scoped to face; session end clears identity"
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "face_performance") {
            check("face_inference_and_close") {
                val bitmap = android.graphics.Bitmap.createBitmap(640, 360, android.graphics.Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.GRAY)
                val engine = LocalFaceEngine(targetContext)
                try {
                    engine.detect(bitmap)
                    val start = android.os.SystemClock.elapsedRealtime()
                    repeat(10) { engine.detect(bitmap) }
                    val average = (android.os.SystemClock.elapsedRealtime() - start) / 10
                    val errors = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()
                    val ready = java.util.concurrent.CountDownLatch(1)
                    val runner = Thread {
                        ready.countDown()
                        try { repeat(10) { engine.detect(bitmap) } } catch (error: Throwable) {
                            if (error !is IllegalStateException || error.message != "Face engine closed") errors.add(error)
                        }
                    }
                    runner.start(); ready.await(); engine.close(); runner.join(5000)
                    require(!runner.isAlive && errors.isEmpty()) { "Concurrent native close failed" }
                    "OK average_detection_ms=$average; concurrent close safe"
                } finally { engine.close(); bitmap.recycle() }
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "speaker") {
            check("speaker_model") { org.vosk.SpeakerModel(SpeakerModelFiles.prepare(targetContext).absolutePath).use { "OK local speaker model loaded" } }
            check("encrypted_voice_profile") {
                val id = "diagvoice" + java.util.UUID.randomUUID().toString().replace("-", "")
                try {
                    EntryPresenceStore(targetContext).use { store ->
                        store.savePerson(id, "TEST GŁOSU")
                        val vector = FloatArray(128) { if (it == 0) 1f else 0f }
                        store.saveVoice(id, vector)
                        store.savePerson(id, "TEST GŁOSU", vector)
                    }
                    EntryPresenceStore(targetContext).use { store -> require(store.voiceProfiles.any { it.personId == id && it.embedding.size == 128 }) }
                    require(VoiceEnrollmentActivity.SENTENCES.size == 5)
                    "OK encrypted voice survives reopen and face-profile update; five enrollment sentences"
                } finally { EntryPresenceStore(targetContext).use { it.deletePerson(id) } }
            }
            finish(Activity.RESULT_OK, results); return
        }
        if (mode == "tablet_tools") {
            val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            if (targetContext.checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                runOnMainSync { activity.requestPermissions(arrayOf(android.Manifest.permission.CAMERA), 1999) }
                val until = System.currentTimeMillis() + 45000
                while (System.currentTimeMillis() < until && targetContext.checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) Thread.sleep(250)
            }
            val tools = TabletTools(activity) { error("No camera in settings checks") }
            check("tablet_status") {
                val data = tools.status()
                require(data.has("battery_percent") && data.has("wifi") && data.getString("rear_camera") == "resident_enrollment_only")
                "OK status and capability fields"
            }
            check("accessibility_screen") {
                val until = System.currentTimeMillis() + 5000
                while (TabletAccessibilityService.current == null && System.currentTimeMillis() < until) Thread.sleep(100)
                val service = TabletAccessibilityService.current ?: error("Accessibility not enabled")
                require(service.inspect().has("package_name"))
                "OK enabled and reading active window metadata"
            }
            check("native_controls") {
                val audio = targetContext.getSystemService(android.media.AudioManager::class.java)
                val originalVolume = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                val prefs = targetContext.getSharedPreferences("iskra-tablet", 0)
                val hadBrightness = prefs.contains("brightness")
                val originalBrightness = prefs.getInt("brightness", 50)
                try {
                    require(tools.execute("set_volume", org.json.JSONObject().put("percent", 40)).getBoolean("ok"))
                    require(tools.execute("set_brightness", org.json.JSONObject().put("percent", 60)).getInt("brightness_percent") == 60)
                    require(runCatching { tools.execute("set_volume", org.json.JSONObject().put("percent", 101)) }.isFailure)
                    require(runCatching { tools.execute("set_brightness", org.json.JSONObject().put("percent", 12.5)) }.isFailure)
                    "OK controls and invalid arguments"
                } finally {
                    audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, originalVolume, 0)
                    runOnMainSync {
                        if (hadBrightness) prefs.edit().putInt("brightness", originalBrightness).apply() else prefs.edit().remove("brightness").apply()
                        activity.window.attributes = activity.window.attributes.apply { screenBrightness = if (hadBrightness) originalBrightness / 100f else -1f }
                    }
                }
            }
            check("front_camera_local") {
                targetContext.stopService(android.content.Intent(targetContext, DoorPresenceService::class.java))
                Thread.sleep(700)
                val image = FrontCameraCapture.capture(targetContext, 0)
                require(image.startsWith("data:image/jpeg;base64,") && image.length > 1000)
                val bytes = android.util.Base64.decode(image.substringAfter("base64,"), android.util.Base64.NO_WRAP)
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val start = android.os.SystemClock.elapsedRealtime()
                val elapsed = LocalFaceEngine(targetContext).use { engine -> engine.detect(bitmap); android.os.SystemClock.elapsedRealtime() - start }
                bitmap.recycle(); bytes.fill(0)
                "OK front JPEG in memory; no upload; model load + detection ms=$elapsed"
            }
            check("persistent_agenda") {
                val request = "diagnostic-" + java.util.UUID.randomUUID()
                val due = System.currentTimeMillis() + 3600000
                val id = LocalAgenda(targetContext).use { store ->
                    val created = store.add("event", "TEST_DIAGNOSTIC", request, due = due, remind = due - 600000)
                    require(created == store.add("event", "TEST_DIAGNOSTIC", request, due = due, remind = due - 600000))
                    created
                }
                LocalAgenda(targetContext).use { store ->
                    require(store.items("id=?", arrayOf(id)).length() == 1)
                    store.mark(id, "cancelled")
                    require(store.items("id=? AND cancelled=0", arrayOf(id)).length() == 0)
                }
                require(runCatching { LocalAgenda.futureTime("2020-01-01T10:00:00+01:00") }.isFailure)
                require(runCatching { LocalAgenda.futureTime("2030-01-01T10:00:00") }.isFailure)
                "OK reopen persistence, idempotency, cancellation and date validation"
            }
            check("message_consent") {
                MemoryDelivery.seen("test-one"); MemoryDelivery.offer("test-one")
                require(!MemoryDelivery.authorized("test-one"))
                MemoryDelivery.confirm("odczytaj wiadomości")
                require(MemoryDelivery.authorized("test-one") && !MemoryDelivery.authorized("test-other"))
                MemoryDelivery.confirm("tak, ale nie czytaj teraz")
                require(!MemoryDelivery.authorized("test-one"))
                MemoryDelivery.seen("test-other")
                require(!MemoryDelivery.authorized("test-one"))
                MemoryDelivery.seen(null)
                "OK no release before consent, wrong recipient and changed identity rejected"
            }
            check("ai_camera_tool_selection") {
                var captured = 0
                val syntheticTools = TabletTools(activity) {
                    captured++
                    val bitmap = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.YELLOW)
                    val bytes = java.io.ByteArrayOutputStream()
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bytes)
                    bitmap.recycle()
                    "data:image/jpeg;base64," + android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)
                }
                val answer = DirectOpenAiClient(targetContext, syntheticTools).ask("Spójrz przed siebie i podaj tylko dominujący kolor zdjęcia. Nie opisuj przedmiotów.", null, "typed_question", false)
                require(captured == 1)
                require(answer.getString("text").lowercase().contains("żół")) { "Expected yellow synthetic image; actual: " + answer.getString("text") }
                "OK model requested one frame; synthetic image only; " + answer.getString("text")
            }
            check("ai_note_and_event") {
                val title = "DIAG_" + java.util.UUID.randomUUID().toString().take(8)
                try {
                    val client = DirectOpenAiClient(targetContext, tools)
                    client.ask("Zapisz lokalną notatkę o dokładnej treści: $title", null, "typed_question", false)
                    val date = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Warsaw")).plusDays(2).withHour(16).withMinute(0).withSecond(0).toOffsetDateTime().toString()
                    client.ask("Dodaj do lokalnego kalendarza wydarzenie o tytule $title na $date z przypomnieniem 15 minut wcześniej.", null, "typed_question", false)
                    LocalAgenda(targetContext).use { store ->
                        require(store.items("kind='note' AND text=? AND cancelled=0", arrayOf(title)).length() == 1) { "AI did not save note" }
                        require(store.items("kind='event' AND text=? AND cancelled=0", arrayOf(title)).length() == 1) { "AI did not save calendar event" }
                    }
                    "OK model saved actual local note and event"
                } finally {
                    LocalAgenda(targetContext).use { store -> val items = store.items("text=?", arrayOf(title)); for(i in 0 until items.length()) store.mark(items.getJSONObject(i).getString("id"), "cancelled") }
                    AgendaReminderReceiver.schedule(targetContext)
                }
            }
            check("photo_and_return") {
                val prefs = targetContext.getSharedPreferences("iskra-tablet", 0)
                val previous = prefs.getString("pending_photo", null)
                var photoId: String? = null
                try {
                    val fake = TabletTools(activity) {
                        val bitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.CYAN)
                        val bytes = java.io.ByteArrayOutputStream(); bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bytes); bitmap.recycle()
                        "data:image/jpeg;base64," + android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)
                    }
                    photoId = fake.execute("take_photo", org.json.JSONObject()).getString("photo_id")
                    require(java.io.File(targetContext.filesDir, "photos/$photoId.jpg").isFile)
                    fake.execute("show_photo", org.json.JSONObject().put("photo_id", photoId))
                    Thread.sleep(1000); require(ContentActivity.visible)
                    Thread.sleep(11000); require(!ContentActivity.visible)
                    "OK private photo saved, displayed, automatic return after 10 seconds"
                } finally {
                    photoId?.let { java.io.File(targetContext.filesDir, "photos/$it.jpg").delete() }
                    if (previous == null) prefs.edit().remove("pending_photo").apply() else prefs.edit().putString("pending_photo", previous).apply()
                }
            }
            check("rear_enrollment_preview") {
                val monitor = addMonitor(EnrollmentActivity::class.java.name, null, false)
                runOnMainSync { activity.startActivity(android.content.Intent(activity, EnrollmentActivity::class.java).putExtra("name", "TEST PODGLĄDU")) }
                val enrollment = waitForMonitorWithTimeout(monitor, 5000) ?: error("Enrollment screen missing")
                try {
                    Thread.sleep(2000)
                    var enabled = false
                    runOnMainSync {
                        fun search(view: android.view.View) {
                            if (view is android.widget.Button && view.text.toString() == "Zrób zdjęcie") enabled = view.isEnabled
                            if (view is android.view.ViewGroup) for (i in 0 until view.childCount) search(view.getChildAt(i))
                        }
                        search(enrollment.window.decorView)
                    }
                    require(enabled) { "Manual rear shutter not ready" }
                    "OK rear preview and manual shutter; no profile created"
                } finally { runOnMainSync { enrollment.finish() }; removeMonitor(monitor) }
            }
            finish(Activity.RESULT_OK, results)
            return
        }
        check("weather_provider") { val data=WeatherClient().fetch("Warszawa","PL",0); "OK " + data.getString("location") + " " + data.getString("visualEffect") }
        check("news_provider") { val data=NewsClient().fetch("PL"); "OK headlines=" + data.getJSONArray("headlines").length() }
        check("ai_weather") { val data=DirectOpenAiClient(targetContext).ask("Jaka jest teraz pogoda w Warszawie?",null,"typed_question",false); "OK " + data.getString("visualEffect") + " " + data.getString("text") }
        check("ai_news") { val data=DirectOpenAiClient(targetContext).ask("Podaj najnowsze wiadomości z Polski.",null,"typed_question",false); "OK " + data.getString("visualEffect") + " " + data.getString("expression") }
        check("voice") { val voice=OpenAiVoice(targetContext); try { val bytes=voice.synthesize("Cześć! Tu ISKRA. Moje pikselowe oczy już wypatrują przygód!", "happy"); val size=bytes.size; bytes.fill(0); "OK bytes=$size" } finally { voice.close() } }
        check("face_models") { LocalFaceEngine(targetContext).use { "OK models loaded" } }
        finish(Activity.RESULT_OK, results)
    }
}
