package com.nira.assistant.browser

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.nira.assistant.data.model.BrowserObservation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional, user-enabled AccessibilityService that observes visible readable
 * content in the user's active browser without bypassing logins, CAPTCHA, or paywalls.
 */
class NiraAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg == packageName) return

        val observation = inspectWindow(root, pkg)
        if (observation.extractedText.isNotBlank() || observation.blockedReason != null) {
            _latestObservation.value = observation
        }
    }

    override fun onInterrupt() {
        // Nothing to hold open
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        _isServiceConnected.value = false
    }

    fun captureCurrentPage(): BrowserObservation? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg == packageName) return null
        val obs = inspectWindow(root, pkg)
        _latestObservation.value = obs
        return obs
    }

    fun scrollPageForward(): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = metrics.heightPixels * 0.72f
        val endY = metrics.heightPixels * 0.28f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 280))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun inspectWindow(root: AccessibilityNodeInfo, pkg: String): BrowserObservation {
        val collectedTexts = mutableListOf<String>()
        val headings = mutableListOf<String>()
        var detectedUrl = ""
        var hasPasswordInput = false
        var hasCaptchaHint = false

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 24 || collectedTexts.size > 90) return

            if (node.isPassword) {
                hasPasswordInput = true
            }

            val viewId = node.viewIdResourceName.orEmpty().lowercase()
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()

            if (detectedUrl.isEmpty() && (viewId.contains("url") || viewId.contains("omnibox") || viewId.contains("address"))) {
                if (text.contains(".") || text.startsWith("http")) {
                    detectedUrl = text
                }
            }

            val candidate = text.ifEmpty { desc }
            if (candidate.length >= 4 && !node.isPassword) {
                val lower = candidate.lowercase()
                if (lower.contains("captcha") || lower.contains("verify you are human") || lower.contains("i'm not a robot")) {
                    hasCaptchaHint = true
                }
                if (candidate.length in 10..110 && (node.isHeading || headings.size < 4)) {
                    if (!headings.contains(candidate)) headings.add(candidate)
                }
                if (!collectedTexts.contains(candidate)) {
                    collectedTexts.add(candidate)
                }
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), depth + 1)
            }
        }

        traverse(root, 0)

        val blockedReason = when {
            hasPasswordInput -> "ওয়েবসাইটে লগইন ফর্ম রয়েছে; নিরাপত্তার জন্য NIRA স্বয়ংক্রিয়ভাবে এটি পূরণ বা অতিক্রম করবে না।"
            hasCaptchaHint -> "ওয়েবসাইটে CAPTCHA যাচাই দেখা যাচ্ছে; অনুগ্রহ করে নিজে ব্রাউজারে যাচাই করুন।"
            collectedTexts.isEmpty() -> "ওয়েবসাইটের তথ্য পড়া যাচ্ছে না।"
            else -> null
        }

        return BrowserObservation(
            packageName = pkg,
            pageTitle = headings.firstOrNull().orEmpty(),
            urlOrDomain = detectedUrl,
            headings = headings.take(5),
            extractedText = collectedTexts.joinToString("\n").take(3500),
            blockedReason = blockedReason
        )
    }

    companion object {
        @Volatile
        private var instance: NiraAccessibilityService? = null

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _latestObservation = MutableStateFlow<BrowserObservation?>(null)
        val latestObservation: StateFlow<BrowserObservation?> = _latestObservation.asStateFlow()

        fun activeInstance(): NiraAccessibilityService? = instance

        fun isEnabledInSettings(context: Context): Boolean {
            val expected = ComponentName(context, NiraAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expected, ignoreCase = true)) {
                    return true
                }
            }
            return false
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
