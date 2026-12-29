package dev.pocketagent.nativeapp

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * User-enabled screen reader foundation.
 * It only reads the current accessibility tree on explicit request from the app.
 * It does not monitor or execute actions in the background.
 */
class PocketAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    fun readVisibleScreen(): String {
        val root = rootInActiveWindow ?: return "No active app window is available."
        return try {
            val lines = ArrayList<String>()
            collectText(root, lines, 0)
            lines.take(MAX_LINES).joinToString("\n").take(MAX_CHARS)
                .ifBlank { "No readable text was found on the current screen." }
        } finally {
            root.recycle()
        }
    }

    private fun collectText(node: AccessibilityNodeInfo, out: MutableList<String>, depth: Int) {
        if (depth > MAX_DEPTH || out.size >= MAX_LINES) return
        val text = node.text?.toString()?.trim().orEmpty()
        val description = node.contentDescription?.toString()?.trim().orEmpty()
        val value = when {
            text.isNotEmpty() -> text
            description.isNotEmpty() -> description
            else -> ""
        }
        if (value.isNotEmpty() && out.lastOrNull() != value) out.add(value)

        for (index in 0 until node.childCount) {
            if (out.size >= MAX_LINES) break
            val child = node.getChild(index) ?: continue
            try {
                collectText(child, out, depth + 1)
            } finally {
                child.recycle()
            }
        }
    }

    companion object {
        @Volatile var instance: PocketAccessibilityService? = null
            private set

        private const val MAX_DEPTH = 18
        private const val MAX_LINES = 120
        private const val MAX_CHARS = 6000
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }
}
