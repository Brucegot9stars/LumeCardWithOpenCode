package com.lumecard.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.core.readBytes
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

class SyncManager(
    private val client: HttpClient
) {
    companion object {
        private const val BACKUP_DIR = "LumeCard"
        private const val DATA_FILENAME = "data.json"
        private const val DATA_PATH = "$BACKUP_DIR/$DATA_FILENAME"
        private const val CONFIG_FILENAME = "config.json"
        private const val CONFIG_PATH = "$BACKUP_DIR/$CONFIG_FILENAME"
        private const val LEGACY_PATH = "lumecard_backup.json"
        private const val MEDIA_DIR = "$BACKUP_DIR/media"
        private const val MANIFEST_PATH = "$BACKUP_DIR/media_manifest.json"
        private const val FONTS_DIR = "$BACKUP_DIR/fonts"
        private const val FONT_MANIFEST_PATH = "$BACKUP_DIR/font_manifest.json"

        private const val HISTORY_DIR = "$BACKUP_DIR/history"
        private const val HISTORY_INDEX_FILENAME = "history_index.json"
        private const val HISTORY_INDEX_PATH = "$BACKUP_DIR/$HISTORY_INDEX_FILENAME"
        private const val MAX_HISTORY = 15
    }

    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun ensureDir(baseUrl: String, username: String, password: String, dir: String) {
        val dirUrl = baseUrl.trimEnd('/') + "/" + dir.trim('/') + "/"
        val r = client.request(dirUrl) {
            method = HttpMethod("MKCOL")
            basicAuth(username, password)
        }
        val s = r.status.value
        // HTTP 405 = Method Not Allowed = directory already exists → success
        if (s != 405 && (s < 200 || s > 299)) {
            throw SyncException("MKCOL $dir failed: $s", s)
        }
    }

    suspend fun uploadData(config: WebDavConfig, json: String): Result<Unit> {
        return try {
            ensureDir(config.url, config.username, config.password, BACKUP_DIR)
            val url = config.url.trimEnd('/') + "/" + DATA_PATH
            val response = client.put(url) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.Json)
                setBody(json)
            }
            if (response.status.isSuccess()) Result.success(Unit)
            else Result.failure(SyncException("Upload data failed: ${response.status}", response.status.value))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadData(config: WebDavConfig): Result<String> {
        return try {
            val url = config.url.trimEnd('/') + "/" + DATA_PATH
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) Result.success(response.bodyAsText())
            else Result.failure(SyncException("Download data failed: ${response.status}", response.status.value))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadConfig(config: WebDavConfig, json: String): Result<Unit> {
        return try {
            ensureDir(config.url, config.username, config.password, BACKUP_DIR)
            val url = config.url.trimEnd('/') + "/" + CONFIG_PATH
            val response = client.put(url) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.Json)
                setBody(json)
            }
            if (response.status.isSuccess()) Result.success(Unit)
            else Result.failure(SyncException("Upload config failed: ${response.status}", response.status.value))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadConfig(config: WebDavConfig): Result<String> {
        return try {
            val url = config.url.trimEnd('/') + "/" + CONFIG_PATH
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) Result.success(response.bodyAsText())
            else Result.failure(SyncException("Download config failed: ${response.status}", response.status.value))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadLegacy(config: WebDavConfig): Result<String> {
        return try {
            val url = config.url.trimEnd('/') + "/" + LEGACY_PATH
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) Result.success(response.bodyAsText())
            else Result.failure(SyncException("No legacy backup found"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadManifest(config: WebDavConfig, manifestJson: String): Result<Unit> {
        return try {
            ensureDir(config.url, config.username, config.password, BACKUP_DIR)
            val url = config.url.trimEnd('/') + "/" + MANIFEST_PATH
            val response = client.put(url) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.Json)
                setBody(manifestJson)
            }
            if (response.status.isSuccess()) Result.success(Unit)
            else Result.failure(SyncException("Upload manifest failed: ${response.status}", response.status.value))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadManifest(config: WebDavConfig): Result<String> {
        return try {
            val url = config.url.trimEnd('/') + "/" + MANIFEST_PATH
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) Result.success(response.bodyAsText())
            else Result.failure(SyncException("Download manifest failed: ${response.status}", response.status.value))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadMedia(config: WebDavConfig, relativePath: String, data: ByteArray): Result<Unit> {
        return try {
            validateMediaPath(relativePath)
            val segments = MEDIA_DIR.split('/') + relativePath.split('/')
            for (index in 1 until segments.size) {
                val dir = segments.take(index).joinToString("/") { it.encodeURLPathPart() }
                ensureDir(config.url, config.username, config.password, dir)
            }
            val url = mediaFileUrl(config, relativePath)
            val response = client.put(url) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.OctetStream)
                setBody(data)
            }
            if (response.status.isSuccess()) Result.success(Unit)
            else Result.failure(SyncException("Upload media failed: ${response.status}", response.status.value))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadMedia(config: WebDavConfig, relativePath: String): Result<ByteArray> {
        return try {
            validateMediaPath(relativePath)
            val url = mediaFileUrl(config, relativePath)
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) {
                val channel = response.bodyAsChannel()
                Result.success(channel.readRemaining().readBytes())
            } else {
                Result.failure(SyncException("Media not found: $relativePath"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mediaFileUrl(config: WebDavConfig, relativePath: String): String = URLBuilder(config.url.trimEnd('/')).apply {
        appendPathSegments(*(MEDIA_DIR.split('/') + relativePath.split('/')).toTypedArray())
    }.buildString()

    private fun fontFileUrl(config: WebDavConfig, fileName: String): String {
        val segments = FONTS_DIR.split("/") + fileName
        return URLBuilder(config.url.trimEnd('/')).apply {
            appendPathSegments(*segments.toTypedArray())
        }.buildString()
    }

    suspend fun uploadFont(config: WebDavConfig, fileName: String, data: ByteArray): Result<Unit> {
        return try {
            ensureDir(config.url, config.username, config.password, FONTS_DIR)
            val response = client.put(fontFileUrl(config, fileName)) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.OctetStream)
                setBody(data)
            }
            if (response.status.isSuccess()) Result.success(Unit)
            else Result.failure(SyncException("Upload font failed: ${response.status}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadFont(config: WebDavConfig, fileName: String): Result<ByteArray> {
        return try {
            val response = client.get(fontFileUrl(config, fileName)) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) {
                Result.success(response.bodyAsChannel().readRemaining().readBytes())
            } else {
                Result.failure(SyncException("Font not found: $fileName"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadFontManifest(config: WebDavConfig, manifestJson: String): Result<Unit> {
        return try {
            ensureDir(config.url, config.username, config.password, BACKUP_DIR)
            val url = config.url.trimEnd('/') + "/" + FONT_MANIFEST_PATH
            val response = client.put(url) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.Json)
                setBody(manifestJson)
            }
            if (response.status.isSuccess()) Result.success(Unit)
            else Result.failure(SyncException("Upload font manifest failed: ${response.status}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadFontManifest(config: WebDavConfig): Result<String> {
        return try {
            val url = config.url.trimEnd('/') + "/" + FONT_MANIFEST_PATH
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) Result.success(response.bodyAsText())
            else Result.failure(SyncException("No font manifest found"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listRemoteFonts(config: WebDavConfig): Result<List<String>> {
        return try {
            val url = config.url.trimEnd('/') + "/" + FONTS_DIR + "/"
            val response = client.request(url) {
                method = HttpMethod("PROPFIND")
                basicAuth(config.username, config.password)
                header("Depth", "1")
            }
            if (response.status == HttpStatusCode.MultiStatus) {
                val body = response.bodyAsText()
                val files = mutableListOf<String>()
                val hrefPattern = Regex("<[dD]:href>([^<]+)</[dD]:href>")
                for (match in hrefPattern.findAll(body)) {
                    val href = match.groupValues[1].trimEnd('/')
                    val name = href.substringAfterLast("/")
                    if (name.isNotEmpty() && href.endsWith("/")) continue
                    if (name.isNotEmpty()) files.add(name)
                }
                files.removeAll { it == FONTS_DIR.substringAfterLast("/") || it.isEmpty() || it == "fonts" }
                Result.success(files)
            } else if (response.status == HttpStatusCode.NotFound) {
                Result.success(emptyList())
            } else {
                Result.failure(SyncException("List fonts failed: ${response.status}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteFont(config: WebDavConfig, fileName: String): Result<Unit> {
        return try {
            val response = client.delete(fontFileUrl(config, fileName)) {
                basicAuth(config.username, config.password)
            }
            if (response.status.isSuccess() || response.status == HttpStatusCode.NotFound) Result.success(Unit)
            else Result.failure(SyncException("Delete font failed: ${response.status}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upload(config: WebDavConfig, json: String): Result<Unit> {
        return uploadData(config, json)
    }

    suspend fun download(config: WebDavConfig): Result<String> {
        return downloadData(config)
    }

    /** Download the current remote data.json, archive it to history/ with timestamp + deviceId. */
    suspend fun archiveCurrentSnapshot(
        config: WebDavConfig,
        direction: String = "上行",
        type: String = "D"
    ): Result<SyncHistoryEntry?> {
        return try {
            val currentResult = downloadData(config)
            if (currentResult.isFailure) return Result.success(null)

            val currentJson = currentResult.getOrThrow()
            val deviceId = try {
                json.decodeFromString(DataExport.serializer(), currentJson).deviceId ?: "unknown"
            } catch (_: Exception) { "unknown" }

            val timestamp = Clock.System.now().toString().replace("T", "_").replace(":", "-").substringBefore("Z")
            val safeDeviceId = deviceId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(16)
            val filename = "${HISTORY_DIR}/${timestamp}_${safeDeviceId}.json"

            ensureDir(config.url, config.username, config.password, HISTORY_DIR)
            val url = config.url.trimEnd('/') + "/" + filename
            val response = client.put(url) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.Json)
                setBody(currentJson)
            }
            if (response.status.isSuccess()) {
                val name = BackupNameGenerator().generateName(direction, type)
                val entry = SyncHistoryEntry(
                    timestamp = Clock.System.now().toString(),
                    deviceId = deviceId,
                    filename = filename,
                    name = name
                )
                updateHistoryIndex(config, entry)
                Result.success(entry)
            } else {
                Result.failure(SyncException("Archive failed: ${response.status}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Append an entry to the remote history_index.json, keeping at most MAX_HISTORY entries. */
    private suspend fun updateHistoryIndex(config: WebDavConfig, newEntry: SyncHistoryEntry): Result<Unit> {
        return try {
            val existingResult = downloadHistoryIndex(config)
            val existing = existingResult.getOrNull() ?: SyncHistoryIndex()
            val allEntries = existing.entries + newEntry
            val pruned = if (allEntries.size > MAX_HISTORY) {
                val toRemove = allEntries.take(allEntries.size - MAX_HISTORY)
                for (old in toRemove) {
                    try {
                        val delUrl = config.url.trimEnd('/') + "/" + old.filename
                        client.delete(delUrl) { basicAuth(config.username, config.password) }
                    } catch (_: Exception) { }
                }
                allEntries.takeLast(MAX_HISTORY)
            } else {
                allEntries
            }
            val updated = SyncHistoryIndex(pruned)
            val indexBody = json.encodeToString(updated)
            val url = config.url.trimEnd('/') + "/" + HISTORY_INDEX_PATH
            val response = client.put(url) {
                basicAuth(config.username, config.password)
                contentType(ContentType.Application.Json)
                setBody(indexBody)
            }
            if (response.status.isSuccess()) Result.success(Unit)
            else Result.failure(SyncException("Update history index failed: ${response.status}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Download the history_index.json from remote. */
    suspend fun downloadHistoryIndex(config: WebDavConfig): Result<SyncHistoryIndex> {
        return try {
            val url = config.url.trimEnd('/') + "/" + HISTORY_INDEX_PATH
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) {
                val index = json.decodeFromString<SyncHistoryIndex>(response.bodyAsText())
                Result.success(index)
            } else {
                Result.success(SyncHistoryIndex())
            }
        } catch (_: Exception) {
            Result.success(SyncHistoryIndex())
        }
    }

    /** Download the content of a specific history snapshot by filename. */
    suspend fun downloadSnapshot(config: WebDavConfig, filename: String): Result<String> {
        return try {
            val url = config.url.trimEnd('/') + "/" + filename
            val response = client.get(url) {
                basicAuth(config.username, config.password)
            }
            if (response.status == HttpStatusCode.OK) Result.success(response.bodyAsText())
            else Result.failure(SyncException("Snapshot not found"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

}

class SyncException(message: String, val statusCode: Int? = null) : Exception(message)

/** Only a confirmed HTTP 404 means absent; auth/network/server failures must abort overwrites. */
fun <T> Result<T>.getOrNullIfNotFound(): T? {
    val failure = exceptionOrNull()
    if (failure is SyncException && failure.statusCode == 404) return null
    return getOrThrow()
}

fun ExportKnowledgeBase.toKnowledgeBase() = com.lumecard.shared.model.KnowledgeBase(
    id = id, name = name, description = description, icon = icon,
    createdAt = try { kotlin.time.Instant.parse(createdAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    updatedAt = try { kotlin.time.Instant.parse(updatedAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    version = version,
    deletedAt = deletedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } },
    syncedAt = syncedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } }
)

fun ExportDeck.toDeck() = com.lumecard.shared.model.Deck(
    id = id, knowledgeBaseId = knowledgeBaseId, name = name, description = description,
    color = color, icon = icon, parentId = parentId,
    createdAt = try { kotlin.time.Instant.parse(createdAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    updatedAt = try { kotlin.time.Instant.parse(updatedAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    version = version,
    deletedAt = deletedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } },
    syncedAt = syncedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } }
)

fun ExportCard.toCard() = com.lumecard.shared.model.Card(
    id = id, deckId = deckId,
    type = try { com.lumecard.shared.model.CardType.valueOf(type) } catch (_: Exception) { com.lumecard.shared.model.CardType.BASIC },
    front = front, back = back, explanation = explanation, title = title, tags = tags,
    media = media, metadata = metadata,
    createdAt = try { kotlin.time.Instant.parse(createdAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    updatedAt = try { kotlin.time.Instant.parse(updatedAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    lastReviewedAt = lastReviewedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } },
    nextReviewAt = nextReviewAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } },
    version = version,
    deletedAt = deletedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } },
    syncedAt = syncedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } }
)

fun ExportReviewLog.toReviewLog() = com.lumecard.shared.model.ReviewLog(
    id = id, cardId = cardId, rating = rating, reviewTime = reviewTime,
    interval = interval, easeFactor = easeFactor, repetitions = repetitions,
    lapseCount = lapseCount,
    reviewedAt = try { kotlin.time.Instant.parse(reviewedAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    version = version,
    deletedAt = deletedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } },
    syncedAt = syncedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } }
)

fun ExportLearningPlan.toLearningPlan() = com.lumecard.shared.model.LearningPlan(
    id = id, name = name, description = description,
    status = try { com.lumecard.shared.model.PlanStatus.valueOf(status) } catch (_: Exception) { com.lumecard.shared.model.PlanStatus.NOT_STARTED },
    isDefault = isDefault, knowledgeBaseIds = knowledgeBaseIds, deckIds = deckIds,
    cardIds = cardIds, totalCards = totalCards, completedCards = completedCards,
    createdAt = try { kotlin.time.Instant.parse(createdAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    updatedAt = try { kotlin.time.Instant.parse(updatedAt) } catch (_: Exception) { kotlin.time.Clock.System.now() },
    version = version,
    deletedAt = deletedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } },
    syncedAt = syncedAt?.let { try { kotlin.time.Instant.parse(it) } catch (_: Exception) { null } }
)

fun com.lumecard.shared.model.KnowledgeBase.toExport() = ExportKnowledgeBase(
    id = id, name = name, description = description, icon = icon,
    createdAt = createdAt.toString(), updatedAt = updatedAt.toString(),
    version = version, deletedAt = deletedAt?.toString(),
    syncedAt = syncedAt?.toString()
)

fun com.lumecard.shared.model.Deck.toExport() = ExportDeck(
    id = id, knowledgeBaseId = knowledgeBaseId, name = name,
    description = description, color = color, icon = icon,
    parentId = parentId, createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(), version = version,
    deletedAt = deletedAt?.toString(), syncedAt = syncedAt?.toString()
)

fun com.lumecard.shared.model.Card.toExport() = ExportCard(
    id = id, deckId = deckId, type = type.name,
    front = front, back = back, explanation = explanation, title = title, tags = tags,
    media = media, metadata = metadata,
    createdAt = createdAt.toString(), updatedAt = updatedAt.toString(),
    lastReviewedAt = lastReviewedAt?.toString(),
    nextReviewAt = nextReviewAt?.toString(),
    version = version, deletedAt = deletedAt?.toString(),
    syncedAt = syncedAt?.toString()
)

fun com.lumecard.shared.model.ReviewLog.toExport() = ExportReviewLog(
    id = id, cardId = cardId, rating = rating,
    reviewTime = reviewTime, interval = interval,
    easeFactor = easeFactor, repetitions = repetitions,
    lapseCount = lapseCount, reviewedAt = reviewedAt.toString(),
    version = version, deletedAt = deletedAt?.toString(),
    syncedAt = syncedAt?.toString()
)

fun com.lumecard.shared.model.LearningPlan.toExport() = ExportLearningPlan(
    id = id, name = name, description = description,
    status = status.name, isDefault = isDefault,
    knowledgeBaseIds = knowledgeBaseIds, deckIds = deckIds,
    cardIds = cardIds, totalCards = totalCards,
    completedCards = completedCards,
    createdAt = createdAt.toString(), updatedAt = updatedAt.toString(),
    version = version, deletedAt = deletedAt?.toString(),
    syncedAt = syncedAt?.toString()
)
