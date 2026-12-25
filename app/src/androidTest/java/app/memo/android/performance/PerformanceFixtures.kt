package app.memo.android.performance

import app.memo.android.data.*

// Test-only, deterministic and within the persisted workspace limits.
object PerformanceFixtures {
    enum class Size(val conversations: Int, val messagesEach: Int, val entities: Int,
                    val relationships: Int, val jobs: Int, val evidence: Int) {
        SMALL(20, 10, 50, 100, 10, 20),
        NORMAL(100, 20, 500, 1000, 60, 75),
        LARGE(160, 125, 1200, 4000, 240, 150)
    }
    fun create(size: Size): AppSnapshot {
        val epoch = 1700000000000L
        fun cid(i: Int) = "fixture-conversation-$i"
        fun eid(i: Int) = "fixture-entity-$i"
        val conversations = (0 until size.conversations).map { i ->
            ConversationRecord(id = cid(i), title = "Synthetic conversation $i",
                createdAt = epoch + i, updatedAt = epoch + i,
                messages = (0 until size.messagesEach).map { j ->
                    ChatMessageRecord(id = "fixture-message-$i-$j", role = if (j % 2 == 0) "USER" else "ASSISTANT",
                        content = "Synthetic searchable topic ${j % 7} conversation $i message $j",
                        createdAt = epoch + i * 1000 + j)
                })
        }
        val entities = (0 until size.entities).map { i ->
            EntityRecord(id = eid(i), type = if (i % 5 == 0) "SELF_MODEL_FACT" else "TASK",
                title = "Synthetic entity $i", description = "Synthetic searchable description $i",
                reviewStatus = if (i % 3 == 0) "PROPOSED" else "APPROVED",
                sourceConversationId = cid(i % size.conversations),
                sourceMessageId = "fixture-message-${i % size.conversations}-0",
                createdAt = epoch + i, updatedAt = epoch + i)
        }
        return AppSnapshot(conversations = conversations, entities = entities,
            relationships = (0 until size.relationships).map { i ->
                EntityRelationship(id = "fixture-relation-$i", fromEntityId = eid(i % size.entities),
                    toEntityId = eid((i + 1 + i / size.entities) % size.entities),
                    relationType = "RELATED", createdAt = epoch + i)
            },
            jobs = (0 until size.jobs).map { i ->
                WorkJobRecord(id = "fixture-job-$i", title = "Synthetic plan $i", goal = "Synthetic goal $i",
                    sourceConversationId = cid(i % size.conversations),
                    sourceMessageId = "fixture-message-${i % size.conversations}-0",
                    createdAt = epoch + i, updatedAt = epoch + i)
            },
            evidence = (0 until size.evidence).map { i ->
                EvidenceRecord(id = "fixture-evidence-$i", title = "Synthetic source $i", sourceUrl = "",
                    kind = if (i % 2 == 0) "SELF_MODEL_SOURCE" else "STUDIO_ARTIFACT",
                    content = "Synthetic source content $i", summary = "Synthetic summary $i", capturedAt = epoch + i)
            })
    }
}
