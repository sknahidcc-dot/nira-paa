package com.nira.assistant.data.repository

import com.nira.assistant.data.local.ConversationEntity
import com.nira.assistant.data.local.MemoryEntity
import com.nira.assistant.data.local.MessageEntity
import com.nira.assistant.data.local.NiraDao
import com.nira.assistant.data.model.ChatMessage
import com.nira.assistant.data.model.ConversationSummary
import com.nira.assistant.data.model.ExportBundle
import com.nira.assistant.data.model.ExportConversation
import com.nira.assistant.data.model.ExportMemory
import com.nira.assistant.data.model.ExportMessage
import com.nira.assistant.data.model.MemoryCategory
import com.nira.assistant.data.model.MemoryItem
import com.nira.assistant.data.model.SourceReference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MemoryRepository(private val dao: NiraDao) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun observeConversations(): Flow<List<ConversationSummary>> =
        dao.observeConversations().map { list ->
            list.map { ConversationSummary(it.id, it.title, it.updatedAt) }
        }

    fun observeMessages(conversationId: Long): Flow<List<ChatMessage>> =
        dao.observeMessages(conversationId).map { list ->
            list.map { it.toDomain() }
        }

    fun observeMemories(): Flow<List<MemoryItem>> =
        dao.observeMemories().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun createConversation(initialTitle: String = "নতুন কথোপকথন"): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(ConversationEntity(title = initialTitle, updatedAt = now))
    }

    suspend fun saveMessage(
        conversationId: Long,
        isUser: Boolean,
        text: String,
        sources: List<SourceReference> = emptyList(),
        actionNote: String? = null
    ) {
        val now = System.currentTimeMillis()
        val encodedSources = json.encodeToString(sources)
        dao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                isUser = isUser,
                text = text,
                sourcesJson = encodedSources,
                actionNote = actionNote,
                createdAt = now
            )
        )
        if (isUser) {
            val existing = dao.getAllMessagesForConversation(conversationId)
            val title = if (existing.count { it.isUser } <= 1) {
                text.trim().take(42).ifEmpty { "নতুন কথোপকথন" }
            } else {
                dao.getAllConversations().firstOrNull { it.id == conversationId }?.title
                    ?: text.trim().take(42)
            }
            dao.updateConversationMeta(conversationId, title, now)
        }
    }

    suspend fun getRecentMessages(conversationId: Long, limit: Int = 10): List<ChatMessage> {
        return dao.getRecentMessages(conversationId, limit).reversed().map { it.toDomain() }
    }

    suspend fun deleteConversation(conversationId: Long) {
        dao.deleteMessagesForConversation(conversationId)
        dao.deleteConversation(conversationId)
    }

    suspend fun clearConversationHistory() {
        dao.clearAllMessages()
        dao.clearAllConversations()
    }

    suspend fun saveMemory(
        category: MemoryCategory,
        content: String,
        keywords: String,
        importance: Int = 2
    ): Long {
        val clean = content.trim()
        if (clean.length < 4) return -1L
        val existing = dao.getAllMemories()
        val duplicate = existing.firstOrNull {
            it.content.equals(clean, ignoreCase = true)
        }
        val now = System.currentTimeMillis()
        if (duplicate != null) {
            dao.updateMemory(duplicate.copy(updatedAt = now, importance = maxOf(duplicate.importance, importance)))
            return duplicate.id
        }
        return dao.insertMemory(
            MemoryEntity(
                category = category.name,
                content = clean,
                keywords = keywords.trim(),
                importance = importance.coerceIn(1, 5),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateMemory(item: MemoryItem) {
        dao.updateMemory(
            MemoryEntity(
                id = item.id,
                category = item.category.name,
                content = item.content.trim(),
                keywords = item.keywords.trim(),
                importance = item.importance.coerceIn(1, 5),
                createdAt = item.createdAt,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMemory(id: Long) {
        dao.deleteMemory(id)
    }

    suspend fun clearAllLocalData() {
        dao.clearAllMessages()
        dao.clearAllConversations()
        dao.clearAllMemories()
    }

    /**
     * Retrieves only the most relevant durable memories for the current query
     * instead of dumping the whole local database to the AI provider.
     */
    suspend fun retrieveRelevantMemories(query: String, maxResults: Int = 6): List<MemoryItem> {
        val all = dao.getAllMemories().map { it.toDomain() }
        if (all.isEmpty()) return emptyList()

        val tokens = query.lowercase()
            .split(Regex("[\\s,।?!.;:]+"))
            .filter { it.length >= 2 }
            .toSet()

        return all
            .map { memory ->
                val haystack = "${memory.content} ${memory.keywords}".lowercase()
                val matchScore = tokens.count { haystack.contains(it) }
                val durabilityBonus = if (memory.category == MemoryCategory.TEMPORARY) 0 else 1
                val score = (matchScore * 10) + (memory.importance * 2) + durabilityBonus
                memory to score
            }
            .sortedByDescending { it.second }
            .take(maxResults)
            .map { it.first }
    }

    suspend fun searchMemoriesOffline(query: String): List<MemoryItem> {
        val all = dao.getAllMemories().map { it.toDomain() }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        return all.filter {
            it.content.lowercase().contains(q) || it.keywords.lowercase().contains(q)
        }
    }

    suspend fun exportToJson(): String {
        val memories = dao.getAllMemories().map {
            ExportMemory(
                category = it.category,
                content = it.content,
                keywords = it.keywords,
                importance = it.importance,
                createdAt = it.createdAt
            )
        }
        val conversations = dao.getAllConversations().map { conv ->
            val msgs = dao.getAllMessagesForConversation(conv.id).map {
                ExportMessage(isUser = it.isUser, text = it.text, createdAt = it.createdAt)
            }
            ExportConversation(title = conv.title, updatedAt = conv.updatedAt, messages = msgs)
        }
        return json.encodeToString(
            ExportBundle(
                exportedAt = System.currentTimeMillis(),
                memories = memories,
                conversations = conversations
            )
        )
    }

    suspend fun importFromJson(rawJson: String): Int {
        val bundle = json.decodeFromString<ExportBundle>(rawJson)
        var importedCount = 0
        val now = System.currentTimeMillis()
        bundle.memories.forEach { m ->
            val category = runCatching { MemoryCategory.valueOf(m.category) }
                .getOrDefault(MemoryCategory.FACT)
            saveMemory(category, m.content, m.keywords, m.importance)
            importedCount++
        }
        bundle.conversations.forEach { conv ->
            val convId = dao.insertConversation(
                ConversationEntity(title = conv.title, updatedAt = conv.updatedAt)
            )
            conv.messages.forEach { msg ->
                dao.insertMessage(
                    MessageEntity(
                        conversationId = convId,
                        isUser = msg.isUser,
                        text = msg.text,
                        createdAt = if (msg.createdAt > 0) msg.createdAt else now
                    )
                )
            }
        }
        return importedCount
    }

    private fun MessageEntity.toDomain(): ChatMessage {
        val parsedSources = runCatching {
            json.decodeFromString<List<SourceReference>>(sourcesJson)
        }.getOrDefault(emptyList())
        return ChatMessage(
            id = id,
            conversationId = conversationId,
            isUser = isUser,
            text = text,
            sources = parsedSources,
            actionNote = actionNote,
            createdAt = createdAt
        )
    }

    private fun MemoryEntity.toDomain(): MemoryItem {
        val parsedCat = runCatching { MemoryCategory.valueOf(category) }
            .getOrDefault(MemoryCategory.FACT)
        return MemoryItem(
            id = id,
            category = parsedCat,
            content = content,
            keywords = keywords,
            importance = importance,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}
