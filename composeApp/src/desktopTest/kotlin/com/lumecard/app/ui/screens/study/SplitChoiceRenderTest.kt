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
import com.lumecard.shared.model.Media
import com.lumecard.shared.model.MediaType
import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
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
        val koin = koinApplication { modules(module { single { strings } }) }
        val scene = ImageComposeScene(420, 320) {
            KoinIsolatedContext(koin) {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        CardContent(
                            card, revealed.value, AnswerDisplayMode.SPLIT, viewportHeightPx = 320f,
                            onConfirmChoice = { revealed.value = true },
                        )
                    }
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
            koin.close()
        }
    }

    @Test
    fun judgmentRevealsItsCorrectionAndLocalAnswerImageAfterOneChoiceIsConfirmed() {
        val strings = I18nManager().apply { setLocale(AppLocale.EN) }
        val image = Files.createTempFile("lumecard-judgment", ".png").toFile()
        val caption = "Illustration of the JVM"
        ImageIO.write(BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB), "png", image)
        val card = Card(
            id = "judgment", deckId = "deck", type = CardType.TRUE_FALSE,
            front = "JVM executes Java source code.", back = "false",
            explanation = "The JVM executes bytecode.",
            media = listOf(Media("jvm", MediaType.IMAGE, image.absolutePath, caption = caption)),
            metadata = mapOf("mediaTarget" to "back"),
        )
        val revealed = mutableStateOf(false)
        val koin = koinApplication { modules(module { single { strings } }) }
        val scene = ImageComposeScene(480, 760) {
            KoinIsolatedContext(koin) {
                MaterialTheme {
                    CardContent(
                        card, revealed.value, AnswerDisplayMode.SPLIT,
                        onConfirmChoice = { revealed.value = true },
                    )
                }
            }
        }
        try {
            var frame = 0L
            fun render() {
                repeat(2) { scene.render(frame++ * 16_666_667L).close() }
            }
            fun nodes(): List<SemanticsNode> {
                fun collect(node: SemanticsNode): List<SemanticsNode> =
                    listOf(node) + node.children.flatMap(::collect)
                return scene.semanticsOwners.flatMap { collect(it.rootSemanticsNode) }
            }
            fun withText(text: String) = nodes().filter { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
            }
            fun hasDecodedImage() = nodes().any { node ->
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(caption) == true
            }
            fun click(text: String) {
                assertTrue(withText(text).single().config[SemanticsActions.OnClick].action!!.invoke())
                render()
            }

            val yes = strings.strings.trueFalseTrue
            val no = strings.strings.trueFalseFalse
            val confirm = strings.strings.studyShowAnswer
            render()
            assertTrue(SemanticsProperties.Disabled in withText(confirm).single().config)
            assertTrue(withText(card.explanation).isEmpty())
            assertTrue(withText(caption).isEmpty())
            assertFalse(hasDecodedImage())
            click(no)
            click(yes)
            assertTrue(withText(yes).single().config[SemanticsProperties.Selected])
            assertFalse(withText(no).single().config[SemanticsProperties.Selected])
            assertTrue(withText(card.explanation).isEmpty())
            click(confirm)
            assertTrue(withText(confirm).isEmpty())
            assertTrue(withText(card.explanation).single().boundsInRoot.height > 0f)
            val revealedCorrectAnswer = withText(no).single { it.config[SemanticsProperties.Selected] }
            assertTrue(revealedCorrectAnswer.boundsInRoot.height > 0f)
            repeat(100) {
                if (!hasDecodedImage()) {
                    Thread.sleep(20)
                    render()
                }
            }
            assertTrue(hasDecodedImage())
        } finally {
            scene.close()
            koin.close()
            image.delete()
        }
    }
}
