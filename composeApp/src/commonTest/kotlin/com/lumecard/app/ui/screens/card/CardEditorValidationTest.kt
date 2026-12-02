package com.lumecard.app.ui.screens.card

import com.lumecard.shared.model.CardType
import com.lumecard.shared.data.ObjectExportBuilder
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CardEditorValidationTest {
    @Test
    fun limitsChangesButPreservesUntouchedLegacyExplanations() {
        val boundary = "x".repeat(ObjectExportBuilder.MAX_TEXT_FIELD - 2) + "😀"
        val legacy = boundary + "y\r\n"
        assertEquals(boundary, explanationForSave("\r\n" + boundary))
        assertNull(explanationForSave(boundary + "y"))
        assertEquals(legacy, explanationForSave(legacy, original = legacy))
        assertNull(explanationForSave(legacy + "z", original = legacy))
        assertEquals(boundary, explanationForSave(boundary, original = legacy))
    }

    @Test
    fun importedClozeAllowsAnExplanationOnlyEditWithAnEmptyBack() {
        val front = "Meet at {{c1::10:30::time}}."
        assertTrue(hasRequiredCardContent(CardType.CLOZE, front, ""))
        assertFalse(hasRequiredCardContent(CardType.CLOZE, "", ""))
        assertFalse(hasRequiredCardContent(CardType.BASIC, front, ""))
    }

    @Test
    fun judgmentRequiresVisibleStatementAndReasonAndAnExactAnswer() {
        val type = CardType.TRUE_FALSE
        assertTrue(hasRequiredCardContent(type, "The front", "false", "Explanation 📌"))
        assertFalse(hasRequiredCardContent(type, "\u200B", "false", "Explanation"))
        assertFalse(hasRequiredCardContent(type, "The front", "False", "Explanation"))
        assertFalse(hasRequiredCardContent(type, "The front", "false", "\uD834\uDD73"))
    }
}
