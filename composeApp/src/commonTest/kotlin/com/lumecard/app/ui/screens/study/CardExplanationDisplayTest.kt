package com.lumecard.app.ui.screens.study

import com.lumecard.shared.model.hasVisibleCardText
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardExplanationDisplayTest {
    @Test
    fun invisibleClipboardCharactersDoNotShowAnEmptyHeading() {
        assertFalse(hasVisibleCardText("\n\u200F\u2060\u0001\t"))
        assertFalse(hasVisibleCardText("\uD834\uDD73\uDB40\uDC01"))
        assertFalse(hasVisibleCardText("\u034F\uFE0F\uDB40\uDD00"))
        assertTrue(hasVisibleCardText("解析\u200F"))
        assertTrue(hasVisibleCardText("📌"))
        assertTrue(hasVisibleCardText("☕\uFE0F"))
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
