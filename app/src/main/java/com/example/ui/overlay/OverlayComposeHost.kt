package com.example.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ui.theme.AppearanceStore
import com.example.ui.theme.PrivacyScreenTheme

/**
 * Lets Compose run in a window that belongs to a service. Compose expects an activity to supply a
 * lifecycle, and a window shown over other apps has none, so this view supplies one.
 *
 * The shield takes its views out of the window and puts them back, for example on rotation. A
 * destroyed lifecycle cannot restart, so each attachment gets a new one with a new composition.
 * State that must survive belongs in fields of the subclass.
 */
@SuppressLint("ViewConstructor")
abstract class OverlayComposeHost(context: Context, private val fillsParent: Boolean) :
    FrameLayout(context) {

    private var owner: Owner? = null

    @Composable
    protected abstract fun Content()

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val newOwner = Owner().also { owner = it }
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(newOwner)
            setViewTreeSavedStateRegistryOwner(newOwner)
            // By default Compose looks for a lifecycle on the root of the window, which is a plain
            // view here. Giving it a recomposer directly avoids that lookup.
            setParentCompositionContext(
                createLifecycleAwareWindowRecomposer(lifecycle = newOwner.lifecycle)
            )
            setContent {
                val appearance by AppearanceStore.get(context).appearance.collectAsStateWithLifecycle()
                PrivacyScreenTheme(appearance) { this@OverlayComposeHost.Content() }
            }
        }
        val size = if (fillsParent) LayoutParams.MATCH_PARENT else LayoutParams.WRAP_CONTENT
        addView(composeView, LayoutParams(size, size))
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        owner?.destroy()
        owner = null
        removeAllViews()
    }

    private class Owner : SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

        init {
            savedState.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }
}
