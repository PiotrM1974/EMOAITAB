package pl.emoaitab.app

import android.app.*
import android.content.*
import android.os.Build

class AgendaReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { notifyDue(context); schedule(context) }
    companion object {
        private const val CHANNEL = "iskra-reminders"
        fun schedule(context: Context) {
            val alarm = context.getSystemService(AlarmManager::class.java)
            val pending = PendingIntent.getBroadcast(context, 701, Intent(context, AgendaReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val next = LocalAgenda(context).use { it.nextAlarm() }
            if (next == null) { alarm.cancel(pending); return }
            // Inexact Android alarm: survives process death, rescheduled on boot; no exact-alarm permission.
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, maxOf(next, System.currentTimeMillis() + 60000), pending)
        }
        fun notifyDue(context: Context) {
            val notifications = context.getSystemService(NotificationManager::class.java)
            notifications.createNotificationChannel(NotificationChannel(CHANNEL, "Przypomnienia ISKRY", NotificationManager.IMPORTANCE_DEFAULT))
            if (!notifications.areNotificationsEnabled()) return
            LocalAgenda(context).use { store ->
                val due = store.due(false)
                for (i in 0 until due.length()) {
                    val item = due.getJSONObject(i)
                    val open = PendingIntent.getActivity(context, 702, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    notifications.notify(item.getString("id").hashCode(), Notification.Builder(context, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("ISKRA · Przypomnienie")
                        .setContentText(item.getString("text")).setStyle(Notification.BigTextStyle().bigText(item.getString("text") + "\n" + item.getString("due_at")))
                        .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).build())
                    store.mark(item.getString("id"), "notified")
                }
            }
        }
    }
}
