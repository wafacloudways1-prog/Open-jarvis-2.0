package com.openjarvis.next.memory

import com.openjarvis.next.data.JarvisRepository
import com.openjarvis.next.data.MemoryEntry

/**
 * Privacy-first personal memory manager.
 * Only sends approved, minimal relevant memories to cloud AI providers.
 */
class MemoryManager(private val repository: JarvisRepository) {

    suspend fun rememberFact(key: String, content: String, category: String = "PREFERENCE"): Long {
        return repository.saveMemory(
            MemoryEntry(
                category = category.uppercase(),
                key = key.trim(),
                content = content.trim(),
                approvedByUser = true
            )
        )
    }

    suspend fun buildMinimalCloudContext(query: String, enabled: Boolean): String {
        if (!enabled) return ""
        val approved = repository.getApprovedMemories()
        if (approved.isEmpty()) return ""
        val qLower = query.lowercase()
        val relevant = approved.filter { entry ->
            entry.category == "PREFERENCE" ||
                qLower.contains(entry.key.lowercase()) ||
                entry.content.lowercase().split(" ").any { word ->
                    word.length > 3 && qLower.contains(word)
                }
        }.take(6)

        if (relevant.isEmpty()) return ""
        return relevant.joinToString("\n") { "- [${it.category}] ${it.key}: ${it.content}" }
    }
}
