package com.lumecard.shared.data

import com.lumecard.shared.model.MediaType
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SkillImportContractTest {
    @Test
    fun generatedSkillFilesMatchTheApplicationImporter() {
        val directory = System.getenv("LUMECARD_SKILL_CONTRACT_DIR")
        assumeTrue("Generate Skill fixtures and set LUMECARD_SKILL_CONTRACT_DIR to run this integration test", directory != null)
        val root = File(requireNotNull(directory))
        val cases = Json.parseToJsonElement(File(root, "manifest.json").readText()).jsonObject.getValue("cases").jsonArray
        assertTrue(cases.isNotEmpty())
        val manager = ExportManager()
        for (element in cases) {
            val case = element.jsonObject
            val name = case.getValue("file").jsonPrimitive.content
            val accepted = case.getValue("accepted").jsonPrimitive.boolean
            val source = File(root, name).readText(Charsets.UTF_8)
            val imported = manager.importData(source)
            if (accepted) {
                val data = assertNotNull(imported, name)
                val shared = assertNotNull(manager.importShareData(source), name)
                assertEquals("share", data.exportType, name)
                assertEquals(1, data.knowledgeBases.size, name)
                assertEquals(1, data.decks.size, name)
                assertEquals(6, data.cards.size, name)
                assertEquals(
                    setOf("BASIC", "CLOZE", "MULTIPLE_CHOICE", "MARKDOWN", "REVERSED", "TRUE_FALSE"),
                    data.cards.map { it.type }.toSet(),
                    name,
                )
                assertTrue(data.cards.all { card -> data.decks.any { it.id == card.deckId } }, name)
                assertTrue(data.reviewLogs.isEmpty() && data.learningPlans.isEmpty(), name)
                val choice = data.cards.single { it.type == "MULTIPLE_CHOICE" }
                val options = choice.back.split("\n").filter { it.isNotBlank() }
                assertTrue(options.size >= 2 && options.any { it.startsWith("+") }, name)
                val sourceChoice = Json.parseToJsonElement(source).jsonObject.getValue("cards").jsonArray
                    .single { it.jsonObject.getValue("type").jsonPrimitive.content == "MULTIPLE_CHOICE" }.jsonObject
                val expectedExplanation = sourceChoice["explanation"]?.jsonPrimitive?.content.orEmpty()
                val expectedBack = sourceChoice.getValue("back").jsonPrimitive.content
                if (name == "explanation_choice.json") assertTrue(expectedExplanation.isNotBlank(), name)
                for (importedChoice in listOf(choice, shared.cards.single { it.type == "MULTIPLE_CHOICE" })) {
                    assertEquals(expectedExplanation, importedChoice.explanation, name)
                    assertEquals(expectedBack, importedChoice.back, name)
                }
                assertImageCardsPreserved(data.cards, name)
                assertImageCardsPreserved(shared.cards, name)
                for (cards in listOf(data.cards, shared.cards)) {
                    val judgment = cards.single { it.type == "TRUE_FALSE" }
                    assertEquals("false", judgment.back, name)
                    assertTrue(judgment.explanation.isNotBlank(), name)
                    assertEquals("https://example.com/jvm-pipeline.png", judgment.media.single().filePath, name)
                    assertEquals("back", judgment.metadata["mediaTarget"], name)
                }
            } else {
                assertNull(imported, name)
                if (name.startsWith("judgment_")) assertNull(manager.importShareData(source), name)
            }
        }
    }

    private fun assertImageCardsPreserved(cards: List<ExportCard>, name: String) {
        val imageCards = cards.filter { it.media.isNotEmpty() }
        assertTrue(imageCards.isNotEmpty(), "$name: builder output must contain at least one image card")
        imageCards.forEach { card ->
            assertTrue(card.media.all { it.type == MediaType.IMAGE }, name)
            assertTrue(card.media.all { it.filePath.isNotBlank() }, name)
            val target = card.metadata["mediaTarget"]
            assertTrue(target == null || target in setOf("front", "back", "both"), name)
            // Alignment and compression travel with each image and must survive the round trip.
            assertTrue(card.media.all { it.alignment in setOf("start", "center", "end") }, name)
        }
        assertTrue(imageCards.any { card -> card.media.any { it.caption.isNotBlank() } }, name)
        // The image_alignment fixture sets end/no-compress; the importer must not normalise it away.
        if (name == "image_alignment.json") {
            val media = imageCards.first().media.first()
            assertEquals("end", media.alignment, name)
            assertFalse(media.compress, name)
        }
    }
}
