package app.memo.android.orchestration

import app.memo.android.runtime.RuntimeRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CapabilityCompilerTest {
    private val registry = RuntimeRegistry()
    private fun task(runtime: String, caps: List<String>, approval: Boolean = false) = TaskSpec(
        id = "task", title = "Task", kind = WorkflowNodeKind.DOMAIN_WORK,
        participant = WorkflowParticipant.DETERMINISTIC, runtimeId = runtime,
        requiredCapabilities = caps, dependsOn = emptyList(),
        inputContract = "Input", outputContract = "Output", postcondition = "Evidence",
        requiresApproval = approval, idempotencyKey = "a".repeat(64)
    )

    @Test fun explicitRequirementsSelectOnlyRegisteredCapabilitiesAndAreDeterministic() {
        val tasks = listOf(task("runtime.browser", listOf("browser.inspect_page")))
        val a = CapabilityCompiler.compileForTasks("Inspect a page", tasks, registry.listRuntimes())
        val b = CapabilityCompiler.compileForTasks("Inspect a page", tasks, registry.listRuntimes())
        assertEquals(listOf("runtime.browser" to "browser.inspect_page"), a.capabilities.map { it.runtimeId to it.capabilityId })
        assertTrue(a.unresolvedRequirements.isEmpty())
        assertEquals(a.manifestSha256, b.manifestSha256)
        assertTrue(a.manifestSha256.matches(Regex("[a-f0-9]{64}")))
    }

    @Test fun missingCapabilityIsReportedForItsExactRuntime() {
        val a = CapabilityCompiler.compileForTasks("Inspect", listOf(task("runtime.browser", listOf("entity.propose"))), registry.listRuntimes())
        assertTrue(a.capabilities.isEmpty())
        assertEquals(listOf("runtime.browser:entity.propose"), a.unresolvedRequirements)
    }

    @Test fun approvalIsDerivedFromExplicitCapabilitiesAndTasks() {
        val a = CapabilityCompiler.compileForTasks("Submit", listOf(task("runtime.browser", listOf("browser.submit_prompt"), true)), registry.listRuntimes())
        assertTrue(a.requiresUserApproval)
        assertTrue(a.capabilities.single().requiresUserApproval)
    }

    @Test fun sourceIntentHashChangesWhenIntentChanges() {
        val tasks = listOf(task("app.jobs", listOf("job.create")))
        val a = CapabilityCompiler.compileForTasks("Intent A", tasks, registry.listRuntimes())
        val b = CapabilityCompiler.compileForTasks("Intent B", tasks, registry.listRuntimes())
        assertNotEquals(a.sourceIntentSha256, b.sourceIntentSha256)
        assertNotEquals(a.manifestSha256, b.manifestSha256)
    }

    @Test fun optionalRuntimeRetainsPermissionStatus() {
        val a = CapabilityCompiler.compileForTasks("Launch", listOf(task("runtime.android.accessibility", listOf("android.launch_app"))), registry.listRuntimes())
        assertEquals("OPTIONAL_PERMISSION", a.capabilities.single().runtimeStatus)
        assertTrue(a.unresolvedRequirements.isEmpty())
    }

    @Test fun unrelatedIntentWordsDoNotSelectCapabilities() {
        val a = CapabilityCompiler.compileForTasks("Build research automation app", listOf(task("app.jobs", listOf("job.create"))), registry.listRuntimes())
        assertEquals(listOf("job.create"), a.capabilities.map { it.capabilityId })
        assertFalse(a.requiresUserApproval)
    }
}
