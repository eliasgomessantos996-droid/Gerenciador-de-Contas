package com.gerenciadordecontas.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.App
import com.gerenciadordecontas.alarmsOf
import com.gerenciadordecontas.domain.Presents
import java.time.Instant
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/** The call to the North Pole. The clock is always a made-up one, so that this still works after Christmas. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR")
class PresentNoticesTest {

    private val app = ApplicationProvider.getApplicationContext<App>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)
    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)

    private val minute = 60_000L
    private val present = Instant.parse("2026-12-28T07:00:00Z").toEpochMilli() // 4h in Brasília
    private var time = present - 90 * minute
    private val notices = PresentNotices(app) { time }
    private val every = Presents.Choice(Presents.everySlot)

    @Before
    fun preparePhone() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"))
        createNoticeChannels(app)
    }

    private fun alarmTime() = alarms.alarmsOf<PresentReceiver>().single().triggerAtMs

    @Test
    fun `it stays silent until the user asks`() {
        notices.schedule()
        assertTrue(alarms.alarmsOf<PresentReceiver>().isEmpty())
    }

    @Test
    fun `there is one exact alarm, 10 minutes before the present`() {
        notices.choose(every)
        val alarm = alarms.alarmsOf<PresentReceiver>().single()
        assertEquals(present - 10 * minute, alarm.triggerAtMs)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)

        val intent = shadowOf(alarm.operation).savedIntent
        assertEquals(ComponentName(app, PresentReceiver::class.java), intent.component)
        assertEquals(present, intent.getLongExtra(PresentReceiver.TIME, 0))
        app.packageManager.getReceiverInfo(intent.component!!, 0) // Fails if the manifest forgot it.

        notices.choose(Presents.Choice())
        assertTrue(alarms.alarmsOf<PresentReceiver>().isEmpty())
    }

    @Test
    fun `it calls the user and waits for the next present`() {
        notices.choose(every)
        time = present - 10 * minute + 40
        notices.deliver(present)
        val notification = shadowOf(notifications.allNotifications.single())
        assertEquals("Presente de Natal em 10 minutos", notification.contentTitle)
        assertEquals("natal", notifications.allNotifications.single().channelId)
        assertEquals(present, notifications.allNotifications.single().`when`)
        assertTrue(notifications.allNotifications.single().extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(present + 120 * minute - 10 * minute, alarmTime())
    }

    @Test
    fun `late, it says how much time is left, and nothing once the present is gone`() {
        notices.choose(every)
        time = present - 3 * minute
        notices.deliver(present)
        assertEquals("Presente de Natal em 3 minutos", shadowOf(notifications.allNotifications.single()).contentTitle)

        app.getSystemService<NotificationManager>()!!.cancelAll()
        time = present + minute
        notices.deliver(present)
        assertEquals(0, notifications.size())
        assertEquals(present + 110 * minute, alarmTime())
    }

    @Test
    fun `nothing at an hour that was left out`() {
        notices.choose(every)
        notices.choose(every.copy(slots = Presents.everySlot - Presents.next(time)!!.slot))
        assertEquals(present + 110 * minute, alarmTime())
        time = present - 10 * minute
        notices.deliver(present) // The alarm that was already on its way.
        assertEquals(0, notifications.size())
    }

    @Test
    fun `in the second part it follows the hours the user corrected`() {
        time = Instant.parse("2026-12-31T06:00:00Z").toEpochMilli()
        notices.choose(every)
        assertEquals("2026-12-31T08:50:00Z", Instant.ofEpochMilli(alarmTime()).toString())
        notices.choose(every.copy(shift = 1))
        assertEquals("2026-12-31T09:50:00Z", Instant.ofEpochMilli(alarmTime()).toString())
        assertEquals(every.copy(shift = 1), PresentNotices(app).choice.value) // Remembered.
    }

    @Test
    fun `after the last present there is nothing left to wait for`() {
        time = Instant.parse("2027-01-04T00:49:00Z").toEpochMilli()
        notices.choose(every)
        assertEquals("2027-01-04T00:50:00Z", Instant.ofEpochMilli(alarmTime()).toString())
        time += minute
        notices.deliver(time + 10 * minute)
        assertEquals(1, notifications.size())
        assertTrue(alarms.alarmsOf<PresentReceiver>().isEmpty())
    }
}
