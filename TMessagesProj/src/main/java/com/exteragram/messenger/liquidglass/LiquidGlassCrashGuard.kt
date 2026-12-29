package com.exteragram.messenger.liquidglass

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.lang.ref.WeakReference

object LiquidGlassCrashGuard {
    private const val PREFS = "lg_crash_guard"
    private const val KEY_STACK = "last_stack"
    private const val KEY_FATAL = "last_fatal"
    private const val KEY_BOOT_COUNT = "rapid_crash_count"
    private const val KEY_LAST_START = "last_start_ms"
    private const val KEY_SAFE_MODE = "safe_mode"
    private const val TAG = "LG_CRASH"

    @Volatile private var installed = false
    @Volatile private var safeMode = false
    @Volatile private var shownDialog = false
    @Volatile private var appCtx: Context? = null
    private var prevHandler: Thread.UncaughtExceptionHandler? = null
    private var lastActivityRef: WeakReference<Activity>? = null

    fun isSafeMode(): Boolean = safeMode

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext ?: ctx
        appCtx = app
        try {
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val lastStart = prefs.getLong(KEY_LAST_START, 0L)
            val prevStack = prefs.getString(KEY_STACK, null)
            val prevFatal = prefs.getBoolean(KEY_FATAL, false)
            var rapid = prefs.getInt(KEY_BOOT_COUNT, 0)

            if (prevFatal && !prevStack.isNullOrEmpty() && (prevStack.contains("liquidglass") || (now - lastStart) in 1..20_000L)) {
                rapid++
            } else if (!prevFatal) {
                rapid = 0
            }
            val enterSafe = prevFatal && !prevStack.isNullOrEmpty() && (prevStack.contains("liquidglass") || rapid >= 2)
            safeMode = enterSafe || prefs.getBoolean(KEY_SAFE_MODE, false)
            prefs.edit()
                .putLong(KEY_LAST_START, now)
                .putInt(KEY_BOOT_COUNT, rapid)
                .putBoolean(KEY_SAFE_MODE, safeMode)
                .apply()

            prevHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { t, e ->
                record("UNCAUGHT:${t.name}", e, fatal = true)
                prevHandler?.uncaughtException(t, e)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to install crash guard", t)
        }
    }

    fun record(where: String, e: Throwable, fatal: Boolean = false) {
        try {
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            val text = "[$where] ${sw.toString().take(6000)}"
            Log.e(TAG, text)
            val app = appCtx ?: return
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val editor = prefs.edit()
                .putString(KEY_STACK, text)
                .putBoolean(KEY_FATAL, fatal)
            if (fatal) {
                editor.putBoolean(KEY_SAFE_MODE, true)
                safeMode = true
                editor.commit()
            } else {
                editor.apply()
            }
            try {
                app.getExternalFilesDir(null)?.let { dir ->
                    File(dir, "lg_last_crash.txt").writeText(text)
                }
            } catch (_: Throwable) {}
        } catch (_: Throwable) {}
    }

    fun unwrapActivity(ctx: Context?): Activity? {
        var cur = ctx
        while (cur is ContextWrapper) {
            if (cur is Activity) return cur
            cur = cur.baseContext
        }
        return null
    }

    fun maybeShowLastCrash(activity: Activity?) {
        if (activity == null || shownDialog || activity.isFinishing || activity.isDestroyed) return
        val app = appCtx ?: activity.applicationContext ?: return
        try {
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val stack = prefs.getString(KEY_STACK, null)
            if (stack.isNullOrEmpty()) return
            shownDialog = true
            lastActivityRef = WeakReference(activity)
            activity.runOnUiThread {
                val act = lastActivityRef?.get() ?: return@runOnUiThread
                if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                try {
                    val tv = TextView(act).apply {
                        text = stack.take(3500)
                        textSize = 11f
                        setTextIsSelectable(true)
                        val p = (16 * act.resources.displayMetrics.density).toInt()
                        setPadding(p, p, p, p)
                    }
                    val scroll = ScrollView(act).apply { addView(tv) }
                    AlertDialog.Builder(act)
                        .setTitle(if (safeMode) "Liquid Glass — Safe Mode (лог сбоя)" else "Liquid Glass — ошибка в хуке")
                        .setView(scroll)
                        .setPositiveButton("Копировать") { _, _ ->
                            val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("LG Crash", stack))
                            Toast.makeText(act, "Скопировано", Toast.LENGTH_SHORT).show()
                        }
                        .setNeutralButton("Сбросить и вкл.") { _, _ ->
                            prefs.edit()
                                .remove(KEY_STACK)
                                .putBoolean(KEY_FATAL, false)
                                .putInt(KEY_BOOT_COUNT, 0)
                                .putBoolean(KEY_SAFE_MODE, false)
                                .apply()
                            safeMode = false
                        }
                        .setNegativeButton("Закрыть") { _, _ ->
                            prefs.edit()
                                .remove(KEY_STACK)
                                .putBoolean(KEY_FATAL, false)
                                .putInt(KEY_BOOT_COUNT, 0)
                                .apply()
                        }
                        .show()
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to show crash dialog", t)
                }
            }
        } catch (_: Throwable) {}
    }
}
