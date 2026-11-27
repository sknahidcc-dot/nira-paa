package com.nira.assistant

import com.nira.assistant.data.model.AiProviderType
import com.nira.assistant.data.model.MemoryCategory
import com.nira.assistant.data.model.MemoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NiraCoreTests {

    @Test
    fun openAiIsMarkedPotentiallyPaidByDefault() {
        assertTrue(AiProviderType.OPENAI.isPotentiallyPaidByDefault)
        assertFalse(AiProviderType.GEMINI.isPotentiallyPaidByDefault)
        assertFalse(AiProviderType.GROQ.isPotentiallyPaidByDefault)
    }

    @Test
    fun durableMemoriesAreDistinguishedFromTemporaryContext() {
        val fact = MemoryItem(
            id = 1L,
            category = MemoryCategory.FACT,
            content = "ব্যবহারকারীর ফোন Redmi Note (Android 12)",
            keywords = "redmi,android,phone"
        )
        val temp = MemoryItem(
            id = 2L,
            category = MemoryCategory.TEMPORARY,
            content = "আজকের আবহাওয়া",
            keywords = "weather"
        )
        assertEquals("ব্যক্তিগত তথ্য", fact.category.labelBn)
        assertEquals("সাময়িক প্রসঙ্গ", temp.category.labelBn)
    }
}
