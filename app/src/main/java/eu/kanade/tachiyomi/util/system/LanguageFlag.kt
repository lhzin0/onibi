package eu.kanade.tachiyomi.util.system

import android.annotation.SuppressLint
import android.content.Context
import java.util.concurrent.ConcurrentHashMap

private const val NO_FLAG = 0

private val flags = ConcurrentHashMap<String, Int>()

/** The flag of [lang], or of the language alone when there's none for its region. Finding it by name takes a while */
@SuppressLint("DiscouragedApi")
fun Context.flagOf(lang: String): Int? {
    val flag = flags.getOrPut(lang) {
        sequenceOf(lang.replace("-", "_"), lang.substringBefore("-"))
            .distinct()
            .map { resources.getIdentifier("ic_flag_$it", "drawable", packageName) }
            .firstOrNull { it != NO_FLAG }
            ?: NO_FLAG
    }
    return flag.takeIf { it != NO_FLAG }
}
