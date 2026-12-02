package com.lumecard.shared.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.lumecard.shared.data.ai.AiClientAdapter
import com.lumecard.shared.data.ai.AiFallbackManager
import com.lumecard.shared.database.LumeCardDatabase
import com.lumecard.shared.model.CardType
import com.lumecard.shared.repository.InMemoryCardRepository
import com.lumecard.shared.repository.InMemoryDeckRepository
import com.lumecard.shared.repository.InMemoryKnowledgeBaseRepository
import com.lumecard.shared.repository.SqlDelightSettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AiCardExplanationTest {
    @Test
    fun completeAndTruncatedResponsesSaveExplainedAndUnexplainedCards() = runBlocking {
        val complete = """
            {"cards":[
              {"front":"Why?","back":"+A\nB","type":"MULTIPLE_CHOICE","explanation":"Because {x}."},
              {"front":"Null","back":"A","explanation":null},
              {"front":"Omitted","back":"B"},
              {"front":"Invalid optional field","back":"C","explanation":["why"]},
              {"front":"A square has three sides.","back":"false","type":" true_false ",
               "explanation":"It has four sides.","mediaTarget":"back",
               "media":[{"filePath":"https://example.com/square.png"}]},
              {"front":"A missing explanation.","back":"true","type":" TRUE_FALSE "}]}
        """.trimIndent()
        var payload = complete
        val http = HttpClient(MockEngine {
            respond("""{"choices":[{"message":{"role":"assistant","content":${JsonPrimitive(payload)}}}]}""")
        })
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            LumeCardDatabase.Schema.create(driver)
            val client = AiClient(http)
            val adapter = AiClientAdapter(client)
            val settings = SqlDelightSettingsRepository(LumeCardDatabase(driver))
            val cards = InMemoryCardRepository()
            val generator = AiCardGenerator(
                adapter, AiFallbackManager(AiConfigManager(settings, client), adapter), AiCardPromptManager(settings),
                InMemoryKnowledgeBaseRepository(), InMemoryDeckRepository(), cards,
            )
            val config = AiConfig("test", "Test", "test", "openai_chat", "https://example.test", "key", "model")
            val request = AiCardRequest(config, AiCardMode.SPECIFY_BOTH, knowledgeBaseId = "kb", deckId = "deck",
                topic = "Test", referenceMaterials = "", cardCount = 6, systemPrompt = "Generate cards")
            for (content in listOf(complete, complete.dropLast(2))) {
                payload = content
                val logs = mutableListOf<LogEntry>()
                val result = generator.generate(request, onLog = { logs += it }).getOrThrow()
                val saved = result.cardIds.map { assertNotNull(cards.getById(it)) }
                assertEquals(listOf("Because {x}.", "", "", "", "It has four sides."), saved.map { it.explanation })
                assertEquals("Invalid optional field", saved[3].front)
                assertEquals("C", saved[3].back)
                assertEquals("+A\nB", saved.first().back)
                val judgment = saved.last()
                assertEquals(CardType.TRUE_FALSE, judgment.type)
                assertEquals("false", judgment.back)
                assertEquals("back", judgment.metadata["mediaTarget"])
                assertEquals("https://example.com/square.png", judgment.media.single().filePath)
                assertEquals(1, logs.count { it.type == LogEntryType.WARNING && it.title == "Invalid true/false cards" })
                assertEquals(content != complete, logs.any { it.type == LogEntryType.WARNING && it.title == "Parse Warning" })
            }
        } finally {
            driver.close()
            http.close()
        }
    }

    @Test
    fun keepsMarkdownIndentAndOnlyCompleteSupplementaryCharacters() {
        assertEquals("    code", aiCardExplanation("\r\n    code\n"))
        val prefix = "x".repeat(ObjectExportBuilder.MAX_TEXT_FIELD - 1)
        assertEquals(prefix, aiCardExplanation(prefix + "😀"))
        val exactLimit = prefix.dropLast(1) + "😀"
        assertEquals(exactLimit, aiCardExplanation(exactLimit + "x"))
    }
}
