package com.lumecard.app.ui.screens.study

import com.lumecard.shared.model.hasVisibleCardExplanation
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardExplanationDisplayTest {
    @Test
    fun invisibleClipboardCharactersDoNotShowAnEmptyHeading() {
        assertFalse(hasVisibleCardExplanation("\n\u200F\u2060\u0001\t"))
        assertTrue(hasVisibleCardExplanation("解析\u200F"))
        assertTrue(hasVisibleCardExplanation("📌"))
    }

    @Test
    fun richTextCardsAlsoAcceptPlainProseAndTypeParameters() {
        assertFalse(hasRichExplanationMarkup("List<T>\n第二行"))
        assertFalse(hasRichExplanationMarkup("Map<A, B>\nB < C"))
        assertTrue(hasRichExplanationMarkup("<p><strong>原因</strong></p>"))
        assertTrue(hasRichExplanationMarkup("first<BR />second"))
        assertFalse(hasRichExplanationMarkup("<img ".repeat(10_000) + "List<T>"))
    }
}
