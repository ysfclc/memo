package app.memo.android.performance

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PerformanceFixtureTest {
    @Test fun fixturesAreDeterministicAndLinked() {
        for (size in PerformanceFixtures.Size.values()) {
            val a = PerformanceFixtures.create(size)
            assertEquals(a, PerformanceFixtures.create(size))
            assertEquals(size.conversations, a.conversations.size)
            assertEquals(size.conversations * size.messagesEach, a.conversations.sumOf { it.messages.size })
            assertEquals(size.entities, a.entities.size)
            assertEquals(size.relationships, a.relationships.size)
            assertEquals(size.jobs, a.jobs.size)
            assertEquals(size.evidence, a.evidence.size)
            val ids = a.entities.map { it.id }.toSet()
            assertTrue(a.relationships.all { it.fromEntityId in ids && it.toEntityId in ids })
            val conversations = a.conversations.map { it.id }.toSet()
            assertTrue(a.entities.all { it.sourceConversationId in conversations })
            assertTrue(a.jobs.all { it.sourceConversationId in conversations })
        }
    }
}
