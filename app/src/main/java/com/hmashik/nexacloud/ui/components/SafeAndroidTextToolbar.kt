package com.hmashik.nexacloud.ui.components

import android.graphics.Rect as AndroidRect
import android.os.Build
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import kotlin.math.roundToInt

/**
 * Lifecycle-safe [TextToolbar] implementation for Compose on Android.
 *
 * Prevents Compose UI 1.7.x's double `ActionMode.finish()` bug when copy/paste/cut/select-all
 * modifies selection and triggers `hide()` synchronously inside `onActionItemClicked`, which
 * otherwise causes `DecorView: Destroying unexpected ActionMode instance of TYPE_FLOATING`.
 */
class SafeAndroidTextToolbar(
    private val view: View
) : TextToolbar {

    override var status: TextToolbarStatus = TextToolbarStatus.Hidden
        private set

    private var actionMode: ActionMode? = null
    private var isFinishing: Boolean = false

    private var contentRect: Rect = Rect.Zero
    private var onCopyRequested: (() -> Unit)? = null
    private var onPasteRequested: (() -> Unit)? = null
    private var onCutRequested: (() -> Unit)? = null
    private var onSelectAllRequested: (() -> Unit)? = null

    private val detachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) {
            hide()
        }
    }

    init {
        view.addOnAttachStateChangeListener(detachListener)
    }

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        this.contentRect = rect
        this.onCopyRequested = onCopyRequested
        this.onPasteRequested = onPasteRequested
        this.onCutRequested = onCutRequested
        this.onSelectAllRequested = onSelectAllRequested

        if (!view.isAttachedToWindow) return

        val existing = actionMode
        if (existing == null) {
            val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                view.startActionMode(FloatingCallback(), ActionMode.TYPE_FLOATING)
            } else {
                view.startActionMode(PrimaryCallback())
            }
            actionMode = started
            status = if (started != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden
        } else {
            existing.invalidate()
        }
    }

    override fun hide() {
        status = TextToolbarStatus.Hidden
        val current = actionMode
        actionMode = null
        if (current != null && !isFinishing) {
            isFinishing = true
            try {
                current.finish()
            } finally {
                isFinishing = false
            }
        }
    }

    private fun handleCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
        if (mode == null || menu == null) return false
        updateMenu(menu)
        return true
    }

    private fun handlePrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
        if (mode == null || menu == null) return false
        updateMenu(menu)
        return true
    }

    private fun handleActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
        val action: (() -> Unit)? = when (item?.itemId) {
            MENU_ID_COPY -> onCopyRequested
            MENU_ID_PASTE -> onPasteRequested
            MENU_ID_CUT -> onCutRequested
            MENU_ID_SELECT_ALL -> onSelectAllRequested
            else -> return false
        }
        action?.invoke()
        // Only finish the ActionMode if the action callback itself did not already hide/destroy it.
        if (mode != null && actionMode === mode) {
            hide()
        }
        return true
    }

    private fun handleDestroyActionMode(mode: ActionMode?) {
        if (actionMode === mode) {
            actionMode = null
            status = TextToolbarStatus.Hidden
        }
    }

    private fun updateMenu(menu: Menu) {
        syncMenuItem(menu, MENU_ID_COPY, 0, android.R.string.copy, onCopyRequested != null)
        syncMenuItem(menu, MENU_ID_PASTE, 1, android.R.string.paste, onPasteRequested != null)
        syncMenuItem(menu, MENU_ID_CUT, 2, android.R.string.cut, onCutRequested != null)
        syncMenuItem(menu, MENU_ID_SELECT_ALL, 3, android.R.string.selectAll, onSelectAllRequested != null)
    }

    private fun syncMenuItem(
        menu: Menu,
        id: Int,
        order: Int,
        titleRes: Int,
        visible: Boolean
    ) {
        val existing = menu.findItem(id)
        if (visible && existing == null) {
            menu.add(Menu.NONE, id, order, titleRes)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
        } else if (!visible && existing != null) {
            menu.removeItem(id)
        }
    }

    private inner class PrimaryCallback : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean =
            handleCreateActionMode(mode, menu)

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean =
            handlePrepareActionMode(mode, menu)

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean =
            handleActionItemClicked(mode, item)

        override fun onDestroyActionMode(mode: ActionMode?) =
            handleDestroyActionMode(mode)
    }

    private inner class FloatingCallback : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean =
            handleCreateActionMode(mode, menu)

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean =
            handlePrepareActionMode(mode, menu)

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean =
            handleActionItemClicked(mode, item)

        override fun onDestroyActionMode(mode: ActionMode?) =
            handleDestroyActionMode(mode)

        override fun onGetContentRect(mode: ActionMode?, view: View?, outRect: AndroidRect?) {
            outRect?.set(
                contentRect.left.roundToInt(),
                contentRect.top.roundToInt(),
                contentRect.right.roundToInt(),
                contentRect.bottom.roundToInt()
            )
        }
    }

    companion object {
        private const val MENU_ID_COPY = android.R.id.copy
        private const val MENU_ID_PASTE = android.R.id.paste
        private const val MENU_ID_CUT = android.R.id.cut
        private const val MENU_ID_SELECT_ALL = android.R.id.selectAll
    }
}
