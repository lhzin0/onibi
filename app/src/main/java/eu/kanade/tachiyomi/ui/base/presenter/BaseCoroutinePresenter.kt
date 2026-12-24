package eu.kanade.tachiyomi.ui.base.presenter

import androidx.annotation.CallSuper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.plus
import java.lang.ref.WeakReference

open class BaseCoroutinePresenter<T> {
    var presenterScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** What a screen follows for as long as it exists goes here, see [restartFollowing] */
    protected var followingScope = newFollowingScope()
        private set

    private var weakView: WeakReference<T>? = null
    protected val view: T?
        get() = weakView?.get()

    /**
     * Attaches a view to the presenter.
     *
     * @param view a view to attach.
     */
    open fun attachView(view: T?) {
        weakView = WeakReference(view)
    }

    open fun onCreate() {
    }

    /**
     * To be called by an [onCreate] that follows anything. It runs again each time the view is made again, as when
     * coming back to the screen, and whatever it had followed until then would go on along with the new ones.
     */
    protected fun restartFollowing() {
        followingScope.cancel()
        followingScope = newFollowingScope()
    }

    private fun newFollowingScope() = presenterScope + SupervisorJob(presenterScope.coroutineContext.job)

    @CallSuper
    open fun onDestroy() {
        presenterScope.cancel()
        weakView = null
    }
}
