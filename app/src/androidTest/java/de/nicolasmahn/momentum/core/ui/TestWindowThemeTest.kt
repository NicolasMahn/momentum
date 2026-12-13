package de.nicolasmahn.momentum.core.ui

import android.content.ComponentName
import android.content.pm.PackageManager
import android.view.ContextThemeWrapper
import androidx.activity.ComponentActivity
import androidx.core.content.withStyledAttributes
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestWindowThemeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun composeHostInheritsTheAppWindowBeforeTheFirstFrame() {
        val app = instrumentation.targetContext
        val host = ComponentName(app, ComponentActivity::class.java)
        assertEquals(app.applicationInfo.theme, app.packageManager.getActivityInfo(host, 0).themeResource)
    }

    @Test
    fun theRunnerUsesDarkWindowsBetweenScreens() {
        val runner = instrumentation.context
        val info = runner.packageManager.getPackageInfo(runner.packageName, PackageManager.GET_ACTIVITIES)
        val windows = info.activities.orEmpty().filter { it.name.startsWith("androidx.test.core.app.") }
        assertTrue("No AndroidX test windows found", windows.isNotEmpty())
        val dark = runner.getColor(android.R.color.background_dark)
        for (activity in windows) {
            val window = ContextThemeWrapper(runner, activity.themeResource)
            window.withStyledAttributes(attrs = intArrayOf(android.R.attr.windowBackground)) {
                assertEquals(activity.name, dark, getColor(0, 0))
            }
        }
    }
}
