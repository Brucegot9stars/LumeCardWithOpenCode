package com.lumecard.shared.data

import com.lumecard.shared.database.LumeCardDatabase
import com.lumecard.shared.AppVersion
import com.lumecard.shared.domain.scheduler.AlgorithmStateCodec
import com.lumecard.shared.domain.scheduler.ReviewMode
import com.lumecard.shared.model.CardType
import com.lumecard.shared.model.PlanStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

class BackupFieldException(val field: String, cause: Throwable) :
    IllegalArgumentException("Invalid stored backup field: $field", cause)

class BackupValidationException(val field: String, val reason: String) :
    IllegalArgumentException("$field: $reason")

data class SkippedLearningHistory(val reviewLogs: Int, val algorithmStates: Int) {
    val hasSkippedRecords: Boolean get() = reviewLogs > 0 || algorithmStates > 0
}

data class SyncBackup(val data: DataExport, val skippedHistory: SkippedLearningHistory)

/** Synchronous database work; callers run it on their platform's IO dispatcher. */
class BackupRestoreService(private val database: LumeCardDatabase) {
    private val queries get() = database.lumeCardDatabaseQueries
    private val json = Json { ignoreUnknownKeys = true }

    fun replaceSettings(settings: Map<String, String>) {
        database.transaction(noEnclosing = true) {
            queries.selectAllSettings().executeAsList()
                .filterNot { PlanProgressKeys.isPlanMetadata(it.key) }
                .forEach { queries.deleteSetting(it.key) }
            settings.filterKeys { !PlanProgressKeys.isPlanMetadata(it) }
                .forEach { (key, value) -> queries.insertSetting(key, value) }
        }
    }

    /** One consistent snapshot, including tombstones and scheduling state. */
    fun snapshot(): DataExport = database.transactionWithResult {
        val settings = queries.selectAllSettings().executeAsList().associate { it.key to it.setting_value }
        DataExport(
            exportDate = Clock.System.now().toString(),
            backupFormatVersion = 2,
            knowledgeBases = queries.selectBackupKnowledgeBases().executeAsList().map {
                ExportKnowledgeBase(it.id, it.name, it.description, it.icon ?: "📁", it.created_at, it.updated_at,
                    it.version, it.deleted_at, it.synced_at)
            },
            decks = queries.selectBackupDecks().executeAsList().map {
                ExportDeck(it.id, it.knowledge_base_id, it.name, it.description, it.color ?: "#4CAF50",
                    it.icon ?: "📚", it.parent_id, it.created_at, it.updated_at, it.version, it.deleted_at, it.synced_at)
            },
            cards = queries.selectBackupCards().executeAsList().map {
                ExportCard(
                    id = it.id, deckId = it.deck_id, type = it.type, title = it.title.orEmpty(),
                    front = it.front, back = it.back, explanation = it.explanation.orEmpty(),
                    tags = snapshotField("Card.tags") { decodeStringList(it.tags) },
                    media = snapshotField("Card.media") { decodeOptional(it.media, "[]") },
                    metadata = snapshotField("Card.metadata") { decodeOptional(it.metadata, "{}") },
                    createdAt = it.created_at, updatedAt = it.updated_at, lastReviewedAt = it.last_reviewed_at,
                    nextReviewAt = it.next_review_at, version = it.version, deletedAt = it.deleted_at, syncedAt = it.synced_at,
                )
            },
            reviewLogs = queries.selectBackupReviewLogs().executeAsList().map {
                ExportReviewLog(it.id, it.card_id, it.rating.exportInt(), it.review_time.exportInt(), it.interval.exportInt(),
                    it.ease_factor.toFloat(), it.repetitions.exportInt(), it.lapse_count.exportInt(), it.reviewed_at,
                    it.version, it.deleted_at, it.synced_at)
            },
            learningPlans = queries.selectBackupLearningPlans().executeAsList().map {
                ExportLearningPlan(
                    id = it.id, name = it.name, description = it.description, status = it.status,
                    isDefault = it.is_default == 1L,
                    knowledgeBaseIds = snapshotField("LearningPlan.knowledge_base_ids") { decodeStringList(it.knowledge_base_ids) },
                    deckIds = snapshotField("LearningPlan.deck_ids") { decodeStringList(it.deck_ids) },
                    cardIds = snapshotField("LearningPlan.card_ids") { decodeStringList(it.card_ids) },
                    totalCards = it.total_cards.exportInt(), completedCards = it.completed_cards.exportInt(),
                    createdAt = it.created_at, updatedAt = it.updated_at, version = it.version,
                    deletedAt = it.deleted_at, syncedAt = it.synced_at,
                    progressSince = settings[PlanProgressKeys.forPlan(it.id)],
                    manuallyCompleted = settings[PlanProgressKeys.manualComplete(it.id)] == "true",
                )
            },
            algorithmStates = queries.selectAllAlgorithmStates().executeAsList().map {
                ExportAlgorithmState(it.card_id, it.mode, it.state_json)
            },
            splashQuotes = ExportSplashQuotes(
                version = settings[SplashQuoteManager.KEY_QUOTES_VERSION]?.toLongOrNull() ?: 0L,
                userQuotes = snapshotField(SplashQuoteManager.KEY_USER_QUOTES) {
                    json.decodeStoredSplashQuotes(settings[SplashQuoteManager.KEY_USER_QUOTES])
                },
                hiddenDefaultIndices = settings[SplashQuoteManager.KEY_HIDDEN_DEFAULTS].orEmpty(),
            ),
        )
    }

    private fun decodeStringList(raw: String?): List<String> {
        val content = raw?.trimStart()
        if (content != null && content.isNotBlank() && content.trimEnd() != "null" && content.first() !in "[{\"") {
            // Match the legacy comma-separated values accepted by the ordinary repository.
            return raw.split(',').filter { it.isNotBlank() }
        }
        return decodeOptional(raw, "[]")
    }

    private inline fun <reified T> decodeOptional(raw: String?, empty: String): T =
        json.decodeFromString(raw?.takeUnless { it.isBlank() || it.trim() == "null" } ?: empty)

    private inline fun <T> snapshotField(field: String, decode: () -> T): T = try {
        decode()
    } catch (e: IllegalArgumentException) {
        throw BackupFieldException(field, e)
    }

    /** Check exactly what will be published before making remote writes. */
    fun snapshotForSync(): SyncBackup = withoutOrphanHistory(snapshot()).also { validatedDeckOrder(it.data) }

    /** Older clients could publish orphan history. Restore the usable rows from those backups. */
    fun replaceFromSync(data: DataExport, syncedAt: Instant): SkippedLearningHistory {
        val prepared = withoutOrphanHistory(data)
        replace(prepared.data, syncedAt)
        return prepared.skippedHistory
    }

    private fun withoutOrphanHistory(data: DataExport): SyncBackup {
        val cardIds = data.cards.mapTo(HashSet(data.cards.size)) { it.id }
        val logs = data.reviewLogs.filter { it.cardId in cardIds }
        val states = data.algorithmStates?.filter { it.cardId in cardIds }
        val skipped = SkippedLearningHistory(
            reviewLogs = data.reviewLogs.size - logs.size,
            algorithmStates = data.algorithmStates.orEmpty().size - states.orEmpty().size,
        )
        // An apparently empty backup with history may have lost its entire card list.
        validate(data.cards.isNotEmpty() || !skipped.hasSkippedRecords, "cards", "Backup contains history but no cards")
        return SyncBackup(
            if (skipped.hasSkippedRecords) data.copy(reviewLogs = logs, algorithmStates = states) else data,
            skipped,
        )
    }

    private fun validatedDeckOrder(data: DataExport): List<ExportDeck> {
        validate(data.exportType == "backup", "exportType", "Expected a full backup")
        validate(data.backupFormatVersion in 1..2, "backupFormatVersion", "Unsupported backup format")
        validate(data.backupFormatVersion == 1 || data.algorithmStates != null, "algorithmStates", "Missing scheduling state")
        validate(data.schemaVersion == AppVersion.SCHEMA_VERSION, "schemaVersion", "Unsupported data schema")
        return validateAndOrderDecks(data)
    }

    /** Validate before deleting, then replace all business data in one transaction. */
    fun replace(data: DataExport, syncedAt: Instant? = null) {
        val decks = validatedDeckOrder(data)
        val syncTime = syncedAt?.toString()
        database.transaction(noEnclosing = true) {
            queries.selectAllSettings().executeAsList().filter { PlanProgressKeys.isPlanMetadata(it.key) }
                .forEach { queries.deleteSetting(it.key) }
            queries.deleteAllCardFts()
            queries.deleteAllAlgorithmStates()
            queries.deleteAllReviewLogs()
            queries.hardDeleteAllCards()
            queries.hardDeleteAllDecks()
            queries.hardDeleteAllKnowledgeBases()
            queries.hardDeleteAllLearningPlans()
            writeRecords(data, decks, syncTime, merge = false)
        }
    }

    /** Preserve local-only records while restoring content, logs and state atomically. */
    fun merge(data: DataExport) {
        val decks = validatedDeckOrder(data)
        database.transaction(noEnclosing = true) { writeRecords(data, decks, null, merge = true) }
    }

    private fun writeRecords(data: DataExport, decks: List<ExportDeck>, syncTime: String?, merge: Boolean) {
        val saveKb = if (merge) queries::upsertBackupKnowledgeBase else queries::insertKnowledgeBase
        val saveDeck = if (merge) queries::upsertBackupDeck else queries::insertDeck
        val saveCard = if (merge) queries::upsertBackupCard else queries::insertCard
        val saveLog = if (merge) queries::insertBackupReviewLogIfAbsent else queries::insertReviewLog
        val savePlan = if (merge) queries::upsertBackupLearningPlan else queries::insertLearningPlan
        data.knowledgeBases.forEach {
            saveKb(it.id, it.name, it.description, it.icon, it.createdAt, it.updatedAt,
                it.version, it.deletedAt, syncTime ?: it.syncedAt)
        }
        decks.forEach {
            saveDeck(it.id, it.knowledgeBaseId, it.name, it.description, it.color, it.icon, it.parentId,
                it.createdAt, it.updatedAt, it.version, it.deletedAt, syncTime ?: it.syncedAt)
        }
        data.cards.forEach {
            saveCard(it.id, it.deckId, it.type, it.title, it.front, it.back, it.explanation, json.encodeToString(it.tags),
                json.encodeToString(it.media), json.encodeToString(it.metadata), it.createdAt, it.updatedAt,
                it.lastReviewedAt, it.nextReviewAt, it.version, it.deletedAt, syncTime ?: it.syncedAt)
            queries.deleteCardFts(it.id)
            if (it.deletedAt == null) queries.insertCardFts(it.id, it.front, it.back, it.tags.joinToString(" "))
        }
        data.reviewLogs.forEach {
            saveLog(it.id, it.cardId, it.rating.toLong(), it.reviewTime.toLong(), it.interval.toLong(),
                it.easeFactor.toDouble(), it.repetitions.toLong(), it.lapseCount.toLong(), it.reviewedAt,
                it.version, it.deletedAt, syncTime ?: it.syncedAt)
        }
        data.learningPlans.forEach {
            savePlan(it.id, it.name, it.description, it.status, if (it.isDefault) 1L else 0L,
                json.encodeToString(it.knowledgeBaseIds), json.encodeToString(it.deckIds), json.encodeToString(it.cardIds),
                it.totalCards.toLong(), it.completedCards.toLong(), it.createdAt, it.updatedAt, it.version,
                it.deletedAt, syncTime ?: it.syncedAt)
            it.progressSince?.let { boundary ->
                val key = PlanProgressKeys.forPlan(it.id)
                val local = if (merge) queries.selectSetting(key).executeAsOneOrNull()?.setting_value else null
                val effective = if (local != null && Instant.parse(local) > Instant.parse(boundary)) local else boundary
                queries.insertSetting(key, effective)
            }
            if (it.manuallyCompleted) queries.insertSetting(PlanProgressKeys.manualComplete(it.id), "true")
        }
        data.algorithmStates.orEmpty().forEach { queries.insertAlgorithmState(it.cardId, it.mode, it.stateJson) }
        // Preserve the existing whole-collection "higher version wins" quote policy.
        data.splashQuotes?.let { quotes ->
            val currentVersion = queries.selectSetting(SplashQuoteManager.KEY_QUOTES_VERSION)
                .executeAsOneOrNull()?.setting_value?.toLongOrNull() ?: 0L
            if (quotes.version > currentVersion) {
                queries.insertSetting(SplashQuoteManager.KEY_USER_QUOTES, json.encodeToString(SplashQuotesCollection(quotes.userQuotes)))
                queries.insertSetting(SplashQuoteManager.KEY_HIDDEN_DEFAULTS, quotes.hiddenDefaultIndices)
                queries.insertSetting(SplashQuoteManager.KEY_QUOTES_VERSION, quotes.version.toString())
            }
        }
    }

    private fun Long.exportInt(): Int {
        require(this in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "Backup integer is out of range" }
        return toInt()
    }

    private fun validate(condition: Boolean, field: String, reason: String) {
        if (!condition) throw BackupValidationException(field, reason)
    }

    private fun validateAndOrderDecks(data: DataExport): List<ExportDeck> {
        fun uniqueIds(ids: List<String>, field: String): Set<String> {
            val unique = ids.toSet()
            validate(ids.all { it.isNotBlank() } && unique.size == ids.size, field, "Blank or duplicate backup IDs")
            return unique
        }
        fun timestamps(entity: String, vararg values: String?) = snapshotField("$entity timestamps") {
            values.filterNotNull().forEach { Instant.parse(it) }
        }
        timestamps("Backup", data.exportDate)
        val kbIds = uniqueIds(data.knowledgeBases.map { it.id }, "KnowledgeBase.id")
        val deckIds = uniqueIds(data.decks.map { it.id }, "Deck.id")
        val cardIds = uniqueIds(data.cards.map { it.id }, "Card.id")
        uniqueIds(data.reviewLogs.map { it.id }, "ReviewLog.id")
        uniqueIds(data.learningPlans.map { it.id }, "LearningPlan.id")
        uniqueIds(data.algorithmStates.orEmpty().map { it.cardId }, "AlgorithmState.cardId")
        data.knowledgeBases.forEach { timestamps("KnowledgeBase", it.createdAt, it.updatedAt, it.deletedAt, it.syncedAt) }
        data.decks.forEach {
            validate(it.knowledgeBaseId in kbIds, "Deck.knowledgeBaseId", "Missing knowledge base")
            validate(it.parentId == null || it.parentId in deckIds, "Deck.parentId", "Missing parent deck")
            timestamps("Deck", it.createdAt, it.updatedAt, it.deletedAt, it.syncedAt)
        }
        data.cards.forEach {
            validate(it.deckId in deckIds, "Card.deckId", "Missing deck")
            snapshotField("Card.type") { CardType.valueOf(it.type) }
            it.trueFalseContentError()?.let { field ->
                throw BackupValidationException("Card.$field", "Invalid true/false card ${it.id}")
            }
            timestamps("Card", it.createdAt, it.updatedAt, it.lastReviewedAt, it.nextReviewAt, it.deletedAt, it.syncedAt)
        }
        data.reviewLogs.forEach {
            validate(it.cardId in cardIds, "ReviewLog.cardId", "Missing card")
            validate(
                it.rating in 1..4 && it.reviewTime >= 0 && it.interval >= 0 && it.repetitions >= 0 && it.lapseCount >= 0,
                "ReviewLog", "Invalid rating, interval, duration or count",
            )
            validate(it.easeFactor.isFinite() && it.easeFactor > 0f, "ReviewLog.easeFactor", "Invalid ease factor")
            timestamps("ReviewLog", it.reviewedAt, it.deletedAt, it.syncedAt)
        }
        data.learningPlans.forEach {
            snapshotField("LearningPlan.status") { PlanStatus.valueOf(it.status) }
            validate(it.totalCards >= 0 && it.completedCards >= 0, "LearningPlan", "Invalid card count")
            timestamps("LearningPlan", it.createdAt, it.updatedAt, it.deletedAt, it.syncedAt, it.progressSince)
        }
        data.algorithmStates.orEmpty().forEach {
            validate(it.cardId in cardIds, "AlgorithmState.cardId", "Missing card")
            snapshotField("AlgorithmState.mode") { ReviewMode.valueOf(it.mode) }
            val state = snapshotField("AlgorithmState.stateJson") { AlgorithmStateCodec.decode(it.stateJson) }
            validate(
                state.stability.isFinite() && state.difficulty.isFinite() && state.easeFactor.isFinite() &&
                    state.intervalDays >= 0 && state.repetitions >= 0 && state.lapses >= 0 && state.stage >= 0,
                "AlgorithmState.stateJson", "Invalid scheduling state values",
            )
        }
        // Iterative topological ordering also rejects cycles without recursive stack growth.
        val children = data.decks.filter { it.parentId != null }.groupBy { it.parentId }
        val pending = ArrayDeque(data.decks.filter { it.parentId == null })
        val ordered = mutableListOf<ExportDeck>()
        while (pending.isNotEmpty()) {
            val deck = pending.removeFirst()
            ordered.add(deck)
            children[deck.id].orEmpty().forEach { pending.addLast(it) }
        }
        validate(ordered.size == data.decks.size, "Deck.parentId", "Backup contains a deck parent cycle")
        return ordered
    }
}
