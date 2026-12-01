package com.lumecard.shared.data

import com.lumecard.shared.model.Card
import com.lumecard.shared.model.CardType
import com.lumecard.shared.model.Deck
import com.lumecard.shared.model.KnowledgeBase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock

/**
 * The explanation field is rendered on every answer, so an oversized value is as damaging as an
 * oversized front: it gets persisted, re-exported and re-rendered. These tests pin the caps that
 * the other card text fields already had.
 */
class CardExplanationLimitsTest {

    private val now = Clock.System.now()

    private fun kb(id: String = "kb") = KnowledgeBase(id = id, name = "KB", createdAt = now, updatedAt = now)
    private fun deck(id: String = "deck", kbId: String = "kb") =
        Deck(id = id, knowledgeBaseId = kbId, name = "Deck", createdAt = now, updatedAt = now)

    private fun card(explanation: String) = Card(
        id = "card",
        deckId = "deck",
        type = CardType.BASIC,
        front = "Q",
        back = "A",
        explanation = explanation,
        createdAt = now,
        updatedAt = now,
    )

    private fun build(cards: List<Card>) =
        ObjectExportBuilder.build(
            // FULL is rejected by build() on purpose; a knowledge base export carries its decks
            // and cards, which is all this test needs.
            ObjectType.KNOWLEDGE_BASE,
            listOf("kb"),
            listOf(kb()),
            listOf(deck()),
            cards,
            now.toString(),
        )

    @Test
    fun oversizedExplanationIsRejectedLikeFrontAndBack() {
        val exactLimit = "x".repeat(ObjectExportBuilder.MAX_TEXT_FIELD)
        val export = (build(listOf(card(exactLimit))) as ObjectBuildResult.Success).data.export
        assertNull(ObjectExportBuilder.validate(export))

        val oversized = exactLimit + "x"
        assertEquals(ObjectBuildResult.Failure(ObjectTransferError.PAYLOAD_TOO_LARGE), build(listOf(card(oversized))))
        val tooLong = export.copy(
            cards = export.cards.map { it.copy(explanation = oversized) },
        )
        assertEquals(ObjectTransferError.PAYLOAD_TOO_LARGE, ObjectExportBuilder.validate(tooLong))
    }

    @Test
    fun explanationReachesTheExportedCard() {
        val source = card("Because the rule only holds for the first option.")
        val export = (build(listOf(source)) as ObjectBuildResult.Success).data.export
        assertEquals(source.explanation, export.cards.single().explanation)
    }
}
