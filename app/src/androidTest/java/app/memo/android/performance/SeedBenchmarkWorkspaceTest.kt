package app.memo.android.performance

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.memo.android.data.EncryptedVault
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeedBenchmarkWorkspaceTest {
    @Test fun seed() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        check(args.getString("d005Disposable") == "true") { "Disposable test installation required" }
        val size = PerformanceFixtures.Size.valueOf(args.getString("d005Size") ?: "NORMAL")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        EncryptedVault(context).write(PerformanceFixtures.create(size))
    }
}
