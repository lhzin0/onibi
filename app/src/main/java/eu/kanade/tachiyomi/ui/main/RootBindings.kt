package eu.kanade.tachiyomi.ui.main

import android.os.Looper
import android.view.LayoutInflater
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import eu.kanade.tachiyomi.databinding.BrowseControllerBinding
import eu.kanade.tachiyomi.databinding.LibraryControllerBinding
import eu.kanade.tachiyomi.databinding.RecentsControllerBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Inflates the layouts of the main tabs ahead of time, as each switch creates its screen again and
 * that's most of what delays it. Each one is used once, then replaced while nothing is moving.
 */
class RootBindings(private val activity: MainActivity, private val recycler: () -> RecyclerView?) {

    private val inflaters = mapOf<Class<out ViewBinding>, (LayoutInflater) -> ViewBinding>(
        BrowseControllerBinding::class.java to BrowseControllerBinding::inflate,
        LibraryControllerBinding::class.java to LibraryControllerBinding::inflate,
        RecentsControllerBinding::class.java to RecentsControllerBinding::inflate,
    )
    private val ready = mutableMapOf<Class<out ViewBinding>, ViewBinding>()
    private var job: Job? = null

    fun <T : ViewBinding> take(type: Class<T>): T? = ready.remove(type)?.let(type::cast)

    fun prepare() {
        job?.cancel()
        job = activity.lifecycleScope.launch {
            inflaters.forEach { (type, inflate) ->
                if (type in ready) return@forEach
                do {
                    delay(IDLE_DELAY)
                    awaitIdle()
                } while (recycler()?.let { it.scrollState != RecyclerView.SCROLL_STATE_IDLE } == true)
                ready[type] = inflate(activity.layoutInflater)
            }
        }
    }

    private suspend fun awaitIdle() = suspendCancellableCoroutine { continuation ->
        Looper.myQueue().addIdleHandler {
            if (continuation.isActive) continuation.resume(Unit)
            false
        }
    }

    companion object {
        private const val IDLE_DELAY = 400L

        /** The layout prepared by the activity of [inflater], if any */
        inline fun <reified T : ViewBinding> take(inflater: LayoutInflater): T? =
            (inflater.context as? MainActivity)?.rootBindings?.take(T::class.java)
    }
}
