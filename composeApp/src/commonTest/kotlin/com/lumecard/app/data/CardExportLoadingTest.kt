package com.lumecard.app.data

import com.lumecard.shared.data.ObjectBuildResult
import com.lumecard.shared.data.ObjectExportBuilder
import com.lumecard.shared.data.ObjectType
import com.lumecard.shared.model.Card
import com.lumecard.shared.model.CardType
import com.lumecard.shared.model.Deck
import com.lumecard.shared.model.KnowledgeBase
import com.lumecard.shared.model.Media
import com.lumecard.shared.model.MediaType
import com.lumecard.shared.repository.CardRepository
import com.lumecard.shared.repository.DeckRepository
import com.lumecard.shared.repository.InMemoryCardRepository
import com.lumecard.shared.repository.InMemoryDeckRepository
import com.lumecard.shared.repository.InMemoryKnowledgeBaseRepository
import com.lumecard.shared.repository.KnowledgeBaseRepository
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant

class CardExportLoadingTest {
    @Test
    fun loadsOnlyRequestedCardsAndTheirDistinctLiveAncestors() = runBlocking {
        val now = Instant.parse("2026-11-30T00:00:00Z")
        val knowledgeBases = listOf(KnowledgeBase("kb", "Library"), KnowledgeBase("other-kb", "Other"))
        val decks = listOf(
            Deck("deleted-parent", "kb", "Deleted", deletedAt = now),
            Deck("parent", "kb", "Parent", parentId = "deleted-parent"),
            Deck("left", "kb", "Left", parentId = "parent"),
            Deck("right", "kb", "Right", parentId = "parent"),
            Deck("other-deck", "other-kb", "Other"),
        )
        val first = Card(
            "first", "left", CardType.BASIC, "Question", "Answer",
            explanation = "Explanation",
            media = listOf(Media("image", MediaType.IMAGE, "diagram.png", "image/png")),
        )
        val cards = listOf(
            first,
            first.copy(id = "second", deckId = "right"),
            first.copy(id = "deleted-card", deckId = "other-deck", deletedAt = now),
            first.copy(id = "unrelated", deckId = "left"),
        )
        val cardReads = mutableListOf<String>()
        val deckReads = mutableListOf<String>()
        val knowledgeBaseReads = mutableListOf<String>()
        val cardRepository = object : CardRepository by InMemoryCardRepository() {
            override fun getAll(): Nothing = error("Card export must use point lookups")
            override suspend fun getById(id: String): Card? {
                cardReads += id
                return cards.find { it.id == id }
            }
        }
        val deckRepository = object : DeckRepository by InMemoryDeckRepository() {
            override fun getAll(): Nothing = error("Card export must use point lookups")
            override suspend fun getById(id: String): Deck? {
                deckReads += id
                return decks.find { it.id == id }
            }
        }
        val knowledgeBaseRepository = object : KnowledgeBaseRepository by InMemoryKnowledgeBaseRepository() {
            override fun getAll(): Nothing = error("Card export must use point lookups")
            override suspend fun getById(id: String): KnowledgeBase? {
                knowledgeBaseReads += id
                return knowledgeBases.find { it.id == id }
            }
        }

        val roots = listOf("second", "first", "second", "deleted-card", "missing")
        val actual = buildCardExport(roots, knowledgeBaseRepository, deckRepository, cardRepository, now.toString())
        val previous = ObjectExportBuilder.build(ObjectType.CARD, roots, knowledgeBases, decks, cards, now.toString())

        assertEquals(previous, actual)
        assertNull(ObjectExportBuilder.validate(assertIs<ObjectBuildResult.Success>(actual).data.export))
        assertEquals(listOf("second", "first", "deleted-card", "missing"), cardReads)
        assertEquals(listOf("right", "parent", "deleted-parent", "left"), deckReads)
        assertEquals(listOf("kb"), knowledgeBaseReads)
    }
}
