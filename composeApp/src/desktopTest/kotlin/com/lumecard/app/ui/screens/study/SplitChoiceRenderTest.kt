package com.lumecard.app.ui.screens.study

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.lumecard.app.i18n.AppLocale
import com.lumecard.app.i18n.I18nManager
import com.lumecard.app.ui.screens.settings.AnswerDisplayMode
import com.lumecard.shared.model.Card
import com.lumecard.shared.model.CardType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

@OptIn(ExperimentalComposeUiApi::class)
class SplitChoiceRenderTest {
    @Test
    fun confirmingALongQuestionRevealsTheExplanationAndKeepsTheSelectionReadOnly() {
        val strings = I18nManager().apply { setLocale(AppLocale.EN) }
        val card = Card(
            id = "test", deckId = "deck", type = CardType.MULTIPLE_CHOICE,
            front = "A long question line.\n".repeat(24), back = "+First\nSecond",
            explanation = "The first option is correct.",
        )
        val revealed = mutableStateOf(false)
        startKoin { modules(module { single { strings } }) }
        val scene = ImageComposeScene(420, 320) {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    CardContent(
                        card, revealed.value, AnswerDisplayMode.SPLIT, viewportHeightPx = 320f,
                        onConfirmChoice = { revealed.value = true },
                    )
                }
            }
        }
        try {
            var frame = 0L
            fun renderFrames(count: Int) {
                repeat(count) { scene.render(frame++ * 16_666_667L).close() }
            }
            fun nodes(): List<SemanticsNode> {
                fun collect(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::collect)
                return scene.semanticsOwners.flatMap { collect(it.rootSemanticsNode) }
            }
            fun withText(text: String) = nodes().filter { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
            }
            fun click(text: String) {
                val node = withText(text).single()
                assertTrue(node.config[SemanticsActions.OnClick].action!!.invoke())
            }

            renderFrames(2)
            assertTrue(withText(card.explanation).isEmpty())
            click("First")
            renderFrames(2)
            click(strings.strings.studyShowAnswer)
            renderFrames(90)
            assertTrue(withText(strings.strings.studyShowAnswer).isEmpty())
            assertTrue(withText(card.explanation).single().boundsInRoot.height > 0f)
            val questionOption = withText("First").first()
            assertEquals(true, questionOption.config[SemanticsProperties.Selected])
            assertTrue(SemanticsProperties.Disabled in questionOption.config)
            assertFalse(withText(strings.strings.studyExplanation).isEmpty())
        } finally {
            scene.close()
            stopKoin()
        }
    }
}
