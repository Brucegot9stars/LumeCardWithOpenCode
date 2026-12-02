package com.lumecard.app.ui.screens.study

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.lumecard.app.i18n.AppLocale
import com.lumecard.app.i18n.I18nManager
import com.lumecard.app.platform.CardImageLoader
import com.lumecard.app.platform.ImageLoadState
import com.lumecard.app.platform.parseImageRefs
import com.lumecard.app.ui.screens.settings.AnswerDisplayMode
import com.lumecard.shared.model.Card
import com.lumecard.shared.model.CardType
import com.lumecard.shared.model.Media
import com.lumecard.shared.model.MediaType
import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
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
        val displayedCard = mutableStateOf(card)
        val revealed = mutableStateOf(false)
        val submitted = mutableStateOf<Boolean?>(null)
        val koin = koinApplication { modules(module { single { strings } }) }
        val scene = ImageComposeScene(480, 760) {
            KoinIsolatedContext(koin) {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        CardContent(
                            displayedCard.value, revealed.value, AnswerDisplayMode.SPLIT,
                            onConfirmChoice = { answer ->
                                submitted.value = answer
                                revealed.value = true
                            },
                            judgmentAnswer = submitted.value,
                        )
                    }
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
            fun decodedImage() = nodes().singleOrNull { node ->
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
            assertEquals(null, decodedImage())
            assertIs<ImageLoadState.Success>(runBlocking { CardImageLoader.load(parseImageRefs(card).single()) })
            assertEquals(Role.RadioButton, withText(no).single().config[SemanticsProperties.Role])
            click(yes)
            displayedCard.value = card.copy(front = "The JVM reads Java source directly.")
            render()
            assertFalse(withText(yes).single().config[SemanticsProperties.Selected])
            assertTrue(SemanticsProperties.Disabled in withText(confirm).single().config)
            click(no)
            click(yes)
            assertTrue(withText(yes).single().config[SemanticsProperties.Selected])
            assertFalse(withText(no).single().config[SemanticsProperties.Selected])
            assertTrue(withText(card.explanation).isEmpty())
            click(confirm)
            assertEquals(true, submitted.value)
            assertTrue(withText(confirm).isEmpty())
            assertTrue(withText(card.explanation).single().boundsInRoot.height > 0f)
            val revealedCorrectAnswer = withText(no).single()
            val revealedWrongAnswer = withText(yes).single()
            assertEquals(listOf(strings.strings.studyCorrectAnswer),
                revealedCorrectAnswer.config.getOrNull(SemanticsProperties.ContentDescription))
            assertEquals(listOf(strings.strings.studyYourAnswer),
                revealedWrongAnswer.config.getOrNull(SemanticsProperties.ContentDescription))
            assertFalse(SemanticsActions.OnClick in revealedCorrectAnswer.config)
            assertFalse(SemanticsActions.OnClick in revealedWrongAnswer.config)
            assertTrue(revealedCorrectAnswer.boundsInRoot.height > 0f)
            repeat(100) {
                if (decodedImage() == null) {
                    Thread.sleep(20)
                    render()
                }
            }
            val answerImage = assertNotNull(decodedImage(), "Answer image was not rendered: ${nodes().map { it.config }}")
            assertTrue(answerImage.boundsInRoot.top >= withText(card.explanation).single().boundsInRoot.bottom)

            revealed.value = false
            render()
            click(no)
            click(confirm)
            assertEquals(false, submitted.value)
            assertEquals(listOf(strings.strings.studyCorrectAnswer),
                withText(no).single().config.getOrNull(SemanticsProperties.ContentDescription))
            assertEquals(null, withText(yes).single().config.getOrNull(SemanticsProperties.ContentDescription))
        } finally {
            scene.close()
            koin.close()
            image.delete()
        }
    }

    @Test
    fun splitJudgmentKeepsFrontAndBothImagesBeforeTheAnswerWithoutRemounting() {
        val strings = I18nManager().apply { setLocale(AppLocale.EN) }
        val image = Files.createTempFile("lumecard-judgment-front", ".png").toFile()
        ImageIO.write(BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB), "png", image)
        val caption = "Illustration for the statement"
        val card = Card(
            id = "judgment-front", deckId = "deck", type = CardType.TRUE_FALSE,
            front = "The JVM executes bytecode.", back = "true",
            explanation = "Java source compiles to bytecode.",
            media = listOf(Media("jvm", MediaType.IMAGE, image.absolutePath, caption = caption)),
        )
        val displayedCard = mutableStateOf(card)
        val revealed = mutableStateOf(false)
        val koin = koinApplication { modules(module { single { strings } }) }
        val scene = ImageComposeScene(480, 760) {
            KoinIsolatedContext(koin) {
                MaterialTheme {
                    CardContent(displayedCard.value, revealed.value, AnswerDisplayMode.SPLIT)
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
            fun images() = nodes().filter { node ->
                node.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(caption) == true
            }

            for (target in listOf("front", "both")) {
                displayedCard.value = card.copy(metadata = mapOf("mediaTarget" to target))
                revealed.value = false
                render()
                repeat(100) {
                    if (images().isEmpty()) {
                        Thread.sleep(20)
                        render()
                    }
                }
                val frontImageId = images().single().id

                revealed.value = true
                render()
                val frontImage = images().single()
                val answer = nodes().single { node ->
                    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == strings.strings.studyAnswer } == true
                }
                assertEquals(frontImageId, frontImage.id, target)
                assertTrue(frontImage.boundsInRoot.bottom <= answer.boundsInRoot.top, target)
            }
        } finally {
            scene.close()
            koin.close()
            image.delete()
        }
    }
}
