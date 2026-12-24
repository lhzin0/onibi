package eu.kanade.tachiyomi.ui.base.presenter

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BaseCoroutinePresenterTest {

    private val updates = MutableSharedFlow<Int>()
    private val seen = mutableListOf<Int>()

    private inner class Presenter : BaseCoroutinePresenter<Any>() {
        override fun onCreate() {
            restartFollowing()
            updates.onEach { seen += it }.launchIn(followingScope)
        }
    }

    @Test
    fun `coming back to a screen doesn't follow the same thing twice`() = runTest {
        val presenter = Presenter()
        presenter.presenterScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))

        repeat(3) { presenter.onCreate() }
        assertEquals(1, updates.subscriptionCount.value)
        updates.emit(7)
        assertEquals(listOf(7), seen)

        presenter.onDestroy()
        assertEquals(0, updates.subscriptionCount.value)
    }
}
