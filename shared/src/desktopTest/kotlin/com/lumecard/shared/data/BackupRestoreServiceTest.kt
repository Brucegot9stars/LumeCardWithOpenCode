package com.lumecard.shared.data

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.lumecard.shared.database.LumeCardDatabase
import com.lumecard.shared.database.initializeDesktopSchema
import com.lumecard.shared.domain.scheduler.AlgorithmState
import com.lumecard.shared.model.Media
import com.lumecard.shared.model.MediaType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class BackupRestoreServiceTest {
    private val date = "2026-01-01T00:00:00Z"
    private val state = Json.encodeToString(AlgorithmState(stability = 7.5, difficulty = 4.0, repetitions = 12))

    private fun backup(cardId: String = "card"): DataExport = DataExport(
        exportDate = date, backupFormatVersion = 2,
        knowledgeBases = listOf(ExportKnowledgeBase("kb", "知识库", createdAt = date, updatedAt = date)),
        decks = listOf(ExportDeck("deck", "kb", "卡组", null, "#4CAF50", "📚", createdAt = date, updatedAt = date)),
        cards = listOf(ExportCard(cardId, "deck", "BASIC", "正面", "背面", tags = listOf("测试"),
            createdAt = date, updatedAt = date)),
        reviewLogs = listOf(ExportReviewLog("log", cardId, 3, 5, 7, 2.5f, 12, 0, date)),
        learningPlans = listOf(ExportLearningPlan("plan", "计划", cardIds = listOf(cardId), createdAt = date, updatedAt = date)),
        algorithmStates = listOf(ExportAlgorithmState(cardId, "FSRS", state)),
        splashQuotes = ExportSplashQuotes(version = 2, hiddenDefaultIndices = "1,3"),
    )

    private fun withDatabase(block: (JdbcSqliteDriver, LumeCardDatabase, BackupRestoreService) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            initializeDesktopSchema(driver)
            val database = LumeCardDatabase(driver)
            block(driver, database, BackupRestoreService(database))
        } finally { driver.close() }
    }

    @Test
    fun snapshotRoundTripIncludesStateAndTombstones() = withDatabase { _, database, service ->
        val original = backup().copy(cards = backup().cards.map {
            it.copy(deletedAt = date, explanation = "    code\n\n依据 🧠")
        })
        service.replace(original)
        val export = ExportManager()
        val decoded = assertNotNull(export.importBackup(export.encodeBackup(service.snapshot())))
        service.replace(decoded)
        assertEquals(state, database.lumeCardDatabaseQueries.selectAlgorithmState("card").executeAsOne().state_json)
        assertEquals(date, database.lumeCardDatabaseQueries.selectCardById("card").executeAsOne().deleted_at)
        assertEquals(original.cards.single().explanation, service.snapshot().cards.single().explanation)
        assertEquals(original.reviewLogs, service.snapshot().reviewLogs)
        assertEquals(original.learningPlans, service.snapshot().learningPlans)
        assertEquals("1,3", service.snapshot().splashQuotes?.hiddenDefaultIndices)
    }

    @Test
    fun judgmentBackupPreservesImagesAndRejectsInvalidRecordsBeforeWriting() = withDatabase { _, _, service ->
        val original = backup()
        val card = original.cards.single().copy(
            type = "TRUE_FALSE", back = "false", explanation = "更正说明 📌",
            media = listOf(Media("image", MediaType.IMAGE, "diagram.png")),
            metadata = mapOf("mediaTarget" to "back"),
        )
        val exporter = ExportManager()
        val valid = original.copy(cards = listOf(card))
        val parsed = assertNotNull(exporter.importBackup(exporter.encodeBackup(valid)))
        service.replaceFromSync(parsed, Instant.parse(date))
        val before = service.snapshot()
        assertEquals(card.copy(syncedAt = date), before.cards.single())
        for ((field, invalid) in listOf(
            "front" to card.copy(front = "\u200B"),
            "back" to card.copy(back = "False"),
            "explanation" to card.copy(explanation = "\uD834\uDD73"),
        )) {
            val encoded = exporter.encodeBackup(valid.copy(cards = listOf(invalid)))
            val malformed = assertNotNull(exporter.importBackup(encoded))
            assertNull(exporter.importData(encoded))
            val error = assertFailsWith<BackupValidationException> {
                service.replaceFromSync(malformed, Instant.parse(date))
            }
            assertEquals("Card.$field", error.field)
            assertTrue(error.reason.contains(card.id))
            val after = service.snapshot()
            assertEquals(before.cards, after.cards)
            assertEquals(before.reviewLogs, after.reviewLogs)
            assertEquals(before.algorithmStates, after.algorithmStates)
        }
    }

    @Test
    fun snapshotReadsEditorQuotesAndLegacyValuesAndRestoresTheEditorFormat() = withDatabase { driver, database, service ->
        service.replace(backup())
        val quotes = listOf(SplashQuoteData("留下自定义语录", "作者"))
        val collection = Json.encodeToString(SplashQuotesCollection(quotes))
        val queries = database.lumeCardDatabaseQueries
        driver.execute(null, "UPDATE Card SET tags = 'first,second', media = '' WHERE id = 'card'", 0, null)
        driver.execute(null, "UPDATE LearningPlan SET card_ids = 'card' WHERE id = 'plan'", 0, null)

        for (stored in listOf(collection, Json.encodeToString(quotes))) {
            queries.insertSetting(SplashQuoteManager.KEY_USER_QUOTES, stored)
            val snapshot = service.snapshot()
            assertEquals(quotes, snapshot.splashQuotes?.userQuotes)
            assertEquals(listOf("first", "second"), snapshot.cards.single().tags)
            assertTrue(snapshot.cards.single().media.isEmpty())
            assertEquals(listOf("card"), snapshot.learningPlans.single().cardIds)
            val restoredQuotes = requireNotNull(snapshot.splashQuotes)
            service.replace(snapshot.copy(splashQuotes = restoredQuotes.copy(version = restoredQuotes.version + 1)))
            assertEquals(collection, queries.selectSetting(SplashQuoteManager.KEY_USER_QUOTES).executeAsOne().setting_value)
        }
    }

    @Test
    fun snapshotIdentifiesMalformedStructuredFields() = withDatabase { driver, _, service ->
        service.replace(backup())
        driver.execute(null, "UPDATE Card SET media = '{}' WHERE id = 'card'", 0, null)
        val error = assertFailsWith<BackupFieldException> { service.snapshot() }
        assertEquals("Card.media", error.field)
        assertNotNull(error.cause)
    }

    @Test
    fun syncSkipsOnlyHistoryWithoutCardsOnUploadAndOnRestoreOfAnOlderUpload() = withDatabase { driver, _, source ->
        val base = backup()
        val original = base.copy(
            cards = base.cards + base.cards.single().copy(id = "deleted", deletedAt = date),
            reviewLogs = base.reviewLogs + base.reviewLogs.single().copy(id = "deleted-log", cardId = "deleted"),
            algorithmStates = base.algorithmStates.orEmpty() + ExportAlgorithmState("deleted", "FSRS", state),
        )
        source.replace(original)
        driver.execute(null, "PRAGMA foreign_keys = OFF", 0, null)
        driver.execute(null, "UPDATE ReviewLog SET card_id = 'missing' WHERE id = 'log'", 0, null)
        driver.execute(null, "UPDATE AlgorithmState SET card_id = 'missing' WHERE card_id = 'card'", 0, null)
        driver.execute(null, "PRAGMA foreign_keys = ON", 0, null)

        val oldSnapshot = source.snapshot()
        val prepared = source.snapshotForSync()
        assertEquals(SkippedLearningHistory(1, 1), prepared.skippedHistory)
        assertEquals(setOf("card", "deleted"), prepared.data.cards.map { it.id }.toSet())
        assertEquals(listOf("deleted-log"), prepared.data.reviewLogs.map { it.id })
        assertEquals(listOf("deleted"), prepared.data.algorithmStates?.map { it.cardId })
        assertEquals(oldSnapshot.copy(exportDate = date), source.snapshot().copy(exportDate = date))

        val exporter = ExportManager()
        withDatabase { _, _, target ->
            target.replace(backup("target-only"))
            // Simulate a download of what an older desktop version uploaded, with FK checks enabled.
            val downloaded = assertNotNull(exporter.importBackup(exporter.encodeBackup(oldSnapshot)))
            assertEquals(prepared.skippedHistory, target.replaceFromSync(downloaded, Instant.parse(date)))
            val restored = target.snapshot()
            assertEquals(setOf("card", "deleted"), restored.cards.map { it.id }.toSet())
            assertEquals(date, restored.cards.single { it.id == "deleted" }.deletedAt)
            assertEquals(listOf("deleted-log"), restored.reviewLogs.map { it.id })
            assertEquals(listOf("deleted"), restored.algorithmStates?.map { it.cardId })
        }
    }

    @Test
    fun syncRefusesBackupMissingAllCardsOrContainingBrokenRequiredReferencesBeforeReplacing() = withDatabase { _, _, service ->
        val original = backup()
        service.replace(original)
        for ((backup, field) in listOf(
            original.copy(cards = emptyList()) to "cards",
            original.copy(cards = original.cards.map { it.copy(deckId = "missing") }) to "Card.deckId",
        )) {
            val error = assertFailsWith<BackupValidationException> {
                service.replaceFromSync(backup, Instant.parse(date))
            }
            assertEquals(field, error.field)
            assertEquals(original.cards, service.snapshot().cards)
            assertEquals(original.reviewLogs, service.snapshot().reviewLogs)
        }
    }

    @Test
    fun childBeforeParentRestoresWithForeignKeysEnabled() = withDatabase { driver, _, service ->
        val parent = backup().decks.single()
        val child = parent.copy(id = "child", parentId = parent.id)
        service.replace(backup().copy(decks = listOf(child, parent)))
        assertEquals(2, service.snapshot().decks.size)
        val foreignKeys = driver.executeQuery(null, "PRAGMA foreign_keys", {
            check(it.next().value)
            QueryResult.Value(it.getLong(0))
        }, 0, null).value
        assertEquals(1L, foreignKeys)
    }

    @Test
    fun invalidReferencesDuplicatesCyclesAndValuesDoNotDeleteLocalData() = withDatabase { _, _, service ->
        val original = backup()
        service.replace(original)
        val expected = service.snapshot()
        val invalid = listOf(
            backup().copy(cards = original.cards.map { it.copy(deckId = "missing") }),
            backup().copy(decks = original.decks.map { it.copy(parentId = it.id) }),
            backup().copy(cards = original.cards + original.cards),
            backup().copy(cards = original.cards.map { it.copy(type = "UNKNOWN") }),
            backup().copy(cards = original.cards.map { it.copy(createdAt = "not-a-date") }),
            backup().copy(algorithmStates = listOf(ExportAlgorithmState("card", "FSRS", "invalid-json"))),
            backup().copy(algorithmStates = null),
            backup().copy(exportType = "share"),
        )
        for (data in invalid) {
            assertFailsWith<Exception> { service.replace(data) }
            assertEquals(expected.copy(exportDate = date), service.snapshot().copy(exportDate = date))
        }
    }

    @Test
    fun failureAfterDeletionRollsBackDataStateSettingsAndIndexWithoutNotifications() = withDatabase { driver, database, service ->
        service.replace(backup())
        val expected = service.snapshot()
        val query = database.lumeCardDatabaseQueries.selectBackupCards()
        var notifications = 0
        val listener = object : Query.Listener {
            override fun queryResultsChanged() { notifications++ }
        }
        query.addListener(listener)
        try {
            driver.execute(null, "CREATE TRIGGER reject_new_card BEFORE INSERT ON Card WHEN NEW.id = 'new' BEGIN SELECT RAISE(ABORT, 'test failure'); END", 0, null)
            assertFailsWith<Exception> { service.replace(backup("new")) }
            assertEquals(expected.copy(exportDate = date), service.snapshot().copy(exportDate = date))
            assertEquals(0, notifications)
            val count = driver.executeQuery(null, "SELECT COUNT(*) FROM CardFTS WHERE card_id = 'card'", {
                check(it.next().value)
                QueryResult.Value(it.getLong(0))
            }, 0, null).value
            assertEquals(1L, count)
            // Restore succeeds once the injected failure is removed; FK enforcement remains active.
            driver.execute(null, "DROP TRIGGER reject_new_card", 0, null)
            service.replace(backup("new"))
            assertEquals("new", service.snapshot().cards.single().id)
            assertTrue(notifications > 0)
        } finally { query.removeListener(listener) }
    }

    @Test
    fun destructiveImportRejectsShareDeltaAndUnknownVersionsButAcceptsLegacy() {
        val manager = ExportManager()
        assertNull(manager.importBackup(manager.encodeBackup(backup().copy(exportType = "share"))))
        assertNull(manager.importBackup(manager.encodeBackup(backup().copy(exportType = "incremental"))))
        assertNull(manager.importBackup(manager.encodeBackup(backup().copy(schemaVersion = Int.MAX_VALUE))))
        assertNull(manager.importBackup(manager.encodeBackup(backup().copy(backupFormatVersion = 3))))
        assertNotNull(manager.importData(manager.encodeBackup(backup().copy(exportType = "share"))))
        val legacy = backup().copy(algorithmStates = null, backupFormatVersion = 1)
        assertNull(assertNotNull(manager.importBackup(manager.encodeBackup(legacy))).algorithmStates)
    }

    @Test
    fun mergePreservesLocalOnlyRowsAndRestoresStateWithoutReplacingParents() = withDatabase { _, database, service ->
        service.replace(backup())
        val extra = backup().cards.single().copy(id = "extra")
        service.merge(backup().copy(cards = backup().cards + extra))
        val updated = backup().copy(cards = backup().cards.map { it.copy(front = "updated", explanation = "reason") })
        service.merge(updated)
        assertEquals(setOf("card", "extra"), service.snapshot().cards.map { it.id }.toSet())
        val mergedCard = database.lumeCardDatabaseQueries.selectCardById("card").executeAsOne()
        assertEquals("updated", mergedCard.front)
        assertEquals("reason", mergedCard.explanation)
        assertEquals(state, database.lumeCardDatabaseQueries.selectAlgorithmState("card").executeAsOne().state_json)
        assertEquals(1, service.snapshot().reviewLogs.size)
    }

    @Test
    fun mergeFailureRollsBackEarlierParentUpdates() = withDatabase { driver, _, service ->
        service.replace(backup())
        val original = service.snapshot()
        driver.execute(null, "CREATE TRIGGER reject_new_card BEFORE INSERT ON Card WHEN NEW.id = 'new' BEGIN SELECT RAISE(ABORT, 'test failure'); END", 0, null)
        assertFailsWith<Exception> { service.merge(backup("new")) }
        assertEquals(original.copy(exportDate = date), service.snapshot().copy(exportDate = date))
    }

    @Test
    fun settingsReplaceFailureRollsBackDeletedSettings() = withDatabase { driver, database, service ->
        val queries = database.lumeCardDatabaseQueries
        queries.insertSetting("sentinel", "keep")
        driver.execute(null, "CREATE TRIGGER reject_setting BEFORE INSERT ON AppSettings WHEN NEW.key = 'bad' BEGIN SELECT RAISE(ABORT, 'test failure'); END", 0, null)
        assertFailsWith<Exception> { service.replaceSettings(mapOf("first" to "new", "bad" to "failure")) }
        assertEquals("keep", queries.selectSetting("sentinel").executeAsOne().setting_value)
        assertNull(queries.selectSetting("first").executeAsOneOrNull())
    }
}
