@file:OptIn(androidx.benchmark.macro.ExperimentalMetricApi::class)

package app.memo.android.benchmark

import androidx.benchmark.macro.*
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkspaceBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()
    private val pkg = "app.memo.android"
    private val device get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    // Dedicated disposable device only. Seed via SeedBenchmarkWorkspaceTest first.
    // Configure a test PIN of 1234; never use a personal device or real workspace.
    private fun unlock() {
        val button = device.wait(Until.findObject(By.text("Unlock workspace")), 10000)
            ?: error("Unlock button missing")
        button.click()
        val pin = device.wait(Until.findObject(By.res("com.android.systemui", "lockPassword")), 10000)
            ?: error("Test PIN entry unavailable; configure disposable emulator credential")
        pin.click()
        for (digit in "1234") {
            val key = device.wait(Until.findObject(By.res("com.android.systemui", "key$digit")), 2000)
            if (key != null) key.click() else { pin.text = "1234"; device.pressEnter(); break }
        }
        check(device.wait(Until.hasObject(By.text("Now")), 15000)) { "Workspace did not unlock" }
    }
    private fun journey(name: String, action: MacrobenchmarkScope.() -> Unit) {
        rule.measureRepeated(
            packageName = pkg,
            metrics = listOf(FrameTimingMetric(), TraceSectionMetric("memo.vault.restore"),
                TraceSectionMetric("memo.collection.restore"), TraceSectionMetric("memo.snapshot.publish"),
                TraceSectionMetric("memo.collection.transform")),
            compilationMode = CompilationMode.Partial(),
            iterations = 5,
            setupBlock = {
                killProcess()
                pressHome()
                startActivityAndWait()
                unlock()
            },
            measureBlock = { action() }
        )
    }
    @Test fun talkSearch() = journey("talkSearch") {
        val search = device.wait(Until.findObject(By.text("Search conversations and messages")), 5000)
            ?: error("Talk search not found")
        // Focusing the field can recompose it and invalidate the UiObject2.
        val bounds = search.visibleBounds
        check(device.click(bounds.centerX(), bounds.centerY())) { "Could not focus search" }
        device.waitForIdle()
        val focused = device.wait(Until.findObject(By.text("Search conversations and messages").focused(true)), 5000)
            ?: device.wait(Until.findObject(By.focused(true)), 5000)
            ?: error("Search field did not receive focus")
        focused.text = "Synthetic"
        device.waitForIdle()
    }
    @Test fun workOpenScroll() = journey("workOpenScroll") {
        val work = device.wait(Until.findObject(By.text("Memory")), 5000) ?: error("Work tab missing")
        work.click()
        check(device.wait(Until.hasObject(By.text("Find saved items")), 10000)) { "Saved item search field missing" }
        device.waitForIdle()
        repeat(3) {
            device.swipe(device.displayWidth / 2, device.displayHeight * 4 / 5,
                device.displayWidth / 2, device.displayHeight / 3, 20)
            device.waitForIdle()
        }
    }
    @Test fun studioOpen() = journey("studioOpen") {
        val studio = device.wait(Until.findObject(By.text("Make")), 5000)
            ?: error("Studio tab not found")
        studio.click()
        device.waitForIdle()
        // Studio is a long, continuous page; exercise its real scroll path so
        // FrameTimingMetric observes rendered frames instead of an idle tab tap.
        device.swipe(device.displayWidth / 2, device.displayHeight * 4 / 5,
            device.displayWidth / 2, device.displayHeight / 3, 20)
        device.waitForIdle()
    }
    @Test fun tabNavigation() = journey("tabNavigation") {
        for (tab in listOf("Memory", "Make", "Now")) {
            val item = device.wait(Until.findObject(By.text(tab)), 5000) ?: error("Missing tab: $tab")
            item.click()
            device.waitForIdle()
        }
    }
    @Test fun coldStartup() {
        rule.measureRepeated(
            packageName = pkg, metrics = listOf(StartupTimingMetric(), FrameTimingMetric(),
                TraceSectionMetric("memo.vault.restore"), TraceSectionMetric("memo.snapshot.publish")),
            compilationMode = CompilationMode.Partial(), startupMode = StartupMode.COLD,
            iterations = 5, setupBlock = { pressHome() },
            measureBlock = { startActivityAndWait(); unlock() }
        )
    }
}
