package com.nocte.tv.dream

import android.os.SystemClock
import android.service.dreams.DreamService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nocte.tv.Out
import com.nocte.tv.ui.look.WarmLight

/**
 * Nocte's screensaver as Android's (a dream): its scene ([Reposo]) in a window of its own. Android starts it
 * after the TV's idle time, never while a video plays (the player keeps the screen on), and only once the TV's settings
 * pick it (Settings.Secure screensaver_components, set on the TV with the household's OK). Not interactive, so the first
 * key ends it and goes nowhere else; the TV's energy settings put it to sleep later, as they do with Google TV's own.
 */
class NocteDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    private var startedAt = 0L

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        // Compose finds its lifecycle and saved state from the window's views
        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        setContentView(ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@NocteDream)
            setViewTreeSavedStateRegistryOwner(this@NocteDream)
            setContent {
                Reposo()
                WarmLight(free = true)
            }
        })
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        startedAt = SystemClock.uptimeMillis()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        current = this
        Out.i("dream: started")
    }

    override fun onDreamingStopped() {
        if (current === this) current = null
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        Out.i("dream: ended after ${(SystemClock.uptimeMillis() - startedAt) / 1000} s")
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        if (current === this) current = null
        if (registry.currentState.isAtLeast(Lifecycle.State.CREATED)) registry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    companion object {
        /** The screensaver while it shows: a phone's first key ends it, as the remote's does. */
        var current by mutableStateOf<NocteDream?>(null)
            private set
    }
}
