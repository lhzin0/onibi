package eu.kanade.tachiyomi.util.system

import android.content.Context
import android.text.format.DateUtils
import dev.icerock.moko.resources.StringResource
import yokai.i18n.MR
import yokai.util.lang.getString
import java.util.*

val Long.timeSpanFromNow: String
    get() = DateUtils.getRelativeTimeSpanString(this).toString()

fun Long.timeSpanFromNow(context: Context): String {
    return if (this == 0L) {
        context.getString(MR.strings.a_while_ago).lowercase(Locale.ROOT)
    } else {
        DateUtils.getRelativeTimeSpanString(this).toString()
    }
}

fun Context.timeSpanFromNow(res: StringResource, time: Long): String {
    val timeSpan = time.timeSpanInSentence(this)
    val text = getString(res, timeSpan)
    return if (text.startsWith(timeSpan)) text.replaceFirstChar(Char::uppercase) else text
}

/** The same as [timeSpanFromNow], to go after other words. Dates are left alone, as months may need the capital */
fun Long.timeSpanInSentence(context: Context): String {
    if (System.currentTimeMillis() - this in 0..<DateUtils.MINUTE_IN_MILLIS) {
        return context.getString(MR.strings.just_now).replaceFirstChar(Char::lowercase)
    }
    val timeSpan = timeSpanFromNow(context)
    val isRelative = System.currentTimeMillis() - this < DateUtils.WEEK_IN_MILLIS
    return if (isRelative) timeSpan.replaceFirstChar(Char::lowercase) else timeSpan
}

/** Like "6 hours ago", with the time of the day instead once it isn't from today */
fun Long.timeOrSpanInSentence(context: Context): String {
    if (this == 0L || DateUtils.isToday(this)) return timeSpanInSentence(context)
    val isRecent = System.currentTimeMillis() - this < 2 * DateUtils.DAY_IN_MILLIS
    return DateUtils.getRelativeDateTimeString(
        context,
        this,
        DateUtils.DAY_IN_MILLIS,
        2 * DateUtils.DAY_IN_MILLIS,
        0,
    ).toString().let { if (isRecent) it.replaceFirstChar(Char::lowercase) else it }
}
fun Context.timeSpanFromNow(res: Int, time: Long) = getString(res, time.timeSpanFromNow(this))

/**
 * Convert local time millisecond value to Calendar instance in UTC
 *
 * @return UTC Calendar instance at supplied time. Null if time is 0.
 */
fun Long.toUtcCalendar(): Calendar? {
    if (this == 0L) {
        return null
    }
    val rawCalendar = Calendar.getInstance().apply {
        timeInMillis = this@toUtcCalendar
    }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            rawCalendar.get(Calendar.YEAR),
            rawCalendar.get(Calendar.MONTH),
            rawCalendar.get(Calendar.DAY_OF_MONTH),
            rawCalendar.get(Calendar.HOUR_OF_DAY),
            rawCalendar.get(Calendar.MINUTE),
            rawCalendar.get(Calendar.SECOND),
        )
    }
}

/**
 * Convert UTC time millisecond to Calendar instance in local time zone
 *
 * @return local Calendar instance at supplied UTC time. Null if time is 0.
 */
fun Long.toLocalCalendar(): Calendar? {
    if (this == 0L) {
        return null
    }
    val rawCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = this@toLocalCalendar
    }
    return Calendar.getInstance().apply {
        clear()
        set(
            rawCalendar.get(Calendar.YEAR),
            rawCalendar.get(Calendar.MONTH),
            rawCalendar.get(Calendar.DAY_OF_MONTH),
            rawCalendar.get(Calendar.HOUR_OF_DAY),
            rawCalendar.get(Calendar.MINUTE),
            rawCalendar.get(Calendar.SECOND),
        )
    }
}
