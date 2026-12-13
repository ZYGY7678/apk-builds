package com.simplemobiletools.smsmessenger.helpers

import android.view.KeyEvent
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * KeyboardNavigationHelper
 * Provides full D-pad / hardware keyboard navigation support for Android 4.4+
 *
 * Usage:
 *  - Call setupRecyclerViewKeyNav(recyclerView) on any RecyclerView
 *  - Call handleActivityKeyEvent(keyCode, event) in Activity.onKeyDown()
 */
object KeyboardNavigationHelper {

    /**
     * Sets up keyboard/D-pad navigation on a RecyclerView.
     * Focuses the first item automatically and handles UP/DOWN arrow keys.
     */
    fun setupRecyclerViewKeyNav(recyclerView: RecyclerView) {
        recyclerView.isFocusable = true
        recyclerView.isFocusableInTouchMode = true
        recyclerView.descendantFocusability = RecyclerView.FOCUS_AFTER_DESCENDANTS

        recyclerView.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(view: View) {
                view.isFocusable = true
                view.isFocusableInTouchMode = true
            }
            override fun onChildViewDetachedFromWindow(view: View) {}
        })

        recyclerView.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            val layoutManager = recyclerView.layoutManager as? LinearLayoutManager ?: return@setOnKeyListener false
            val focusedChild = recyclerView.focusedChild
            val currentPos = if (focusedChild != null) recyclerView.getChildAdapterPosition(focusedChild) else RecyclerView.NO_ID.toInt()

            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_TAB -> {
                    val nextPos = if (currentPos == RecyclerView.NO_POSITION) 0 else currentPos + 1
                    focusItemAt(recyclerView, nextPos)
                    true
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    val prevPos = if (currentPos <= 0) 0 else currentPos - 1
                    focusItemAt(recyclerView, prevPos)
                    true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    focusedChild?.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun focusItemAt(recyclerView: RecyclerView, position: Int) {
        val adapter = recyclerView.adapter ?: return
        if (position < 0 || position >= adapter.itemCount) return
        recyclerView.scrollToPosition(position)
        recyclerView.post {
            val vh = recyclerView.findViewHolderForAdapterPosition(position)
            vh?.itemView?.requestFocus()
        }
    }

    /**
     * Handle global key events at Activity level.
     * Pass this into Activity.onKeyDown() for back/menu/search key handling.
     */
    fun handleActivityKeyEvent(keyCode: Int, onBack: (() -> Unit)? = null, onMenu: (() -> Unit)? = null): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_BACK -> { onBack?.invoke(); true }
            KeyEvent.KEYCODE_MENU -> { onMenu?.invoke(); true }
            else -> false
        }
    }

    /**
     * Makes a list of Views navigable via D-pad in sequence.
     * nextFocusDown/Up are set automatically in order.
     */
    fun chainFocusViews(vararg views: View) {
        for (i in views.indices) {
            views[i].isFocusable = true
            views[i].isFocusableInTouchMode = true
            if (i < views.size - 1) {
                views[i].nextFocusDownId = views[i + 1].id
                views[i].nextFocusForwardId = views[i + 1].id
            }
            if (i > 0) {
                views[i].nextFocusUpId = views[i - 1].id
            }
        }
    }
}
