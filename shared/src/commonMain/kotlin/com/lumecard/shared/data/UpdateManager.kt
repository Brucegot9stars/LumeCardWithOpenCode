package com.lumecard.shared.data

import com.lumecard.shared.AppVersion
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentLength
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class UpdateInfo(
    val version: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val publishedAt: String,
    val hasUpdate: Boolean,
    val assets: List<UpdateAsset> = emptyList()
)

data class UpdateAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long
)

enum class UpdatePlatform { ANDROID, DESKTOP }

sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data class UpdateAvailable(val info: UpdateInfo) : UpdateState()
    data object UpToDate : UpdateState()
    data class Error(val message: String) : UpdateState()
    data class Downloading(val downloaded: Long = 0, val total: Long = 0) : UpdateState()
    data object Installing : UpdateState()
    data object Complete : UpdateState()
}

class UpdateManager(
    private val client: HttpClient
) {
    companion object {
        private const val RELEASES_URL = "https://api.github.com/repos/Brucegot9stars/LumeCardWithOpenCode/releases"
    }

    private val json = Json { ignoreUnknownKeys = true }

    private val downloadClient = HttpClient {
        install(HttpTimeout) {
            requestTimeoutMillis = 600_000
            connectTimeoutMillis = 60_000
        }
        expectSuccess = false
    }

    suspend fun checkForUpdate(
        currentVersion: String = AppVersion.VERSION_NAME,
        platform: UpdatePlatform = UpdatePlatform.ANDROID,
    ): UpdateInfo? {
        return try {
            val installed = ReleaseVersion.parse(currentVersion.removePrefix("v")) ?: return null
            applicationReleases().mapNotNull { (version, release) ->
                val assets = release.assetsFor(platform)
                if (assets.isEmpty()) null else release.toUpdateInfo(assets, version > installed)
            }.firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getReleaseHistory(): List<UpdateInfo> {
        return try {
            applicationReleases().map { (_, release) ->
                release.toUpdateInfo(release.assetsFor(UpdatePlatform.ANDROID) + release.assetsFor(UpdatePlatform.DESKTOP))
            }.filter { it.assets.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun downloadApk(
        url: String,
        destPath: String,
        expectedSize: Long = 0,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ): Boolean {
        return try {
            withContext(Dispatchers.Default) {
                val response = downloadClient.get(url) {
                    header("User-Agent", "LumeCard/Android")
                }
                if (!response.status.isSuccess()) {
                    throw SyncException("HTTP ${response.status.value}: ${response.status.description}")
                }

                val totalBytes = expectedSize.takeIf { it > 0 } ?: response.contentLength() ?: 0L
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(16384)
                val allBytes = ArrayList<ByteArray>()
                var downloadedBytes = 0L
                while (true) {
                    val bytesRead = channel.readAvailable(buffer, 0, buffer.size)
                    if (bytesRead == -1) break
                    allBytes.add(buffer.copyOf(bytesRead))
                    downloadedBytes += bytesRead
                    if (totalBytes > 0 && downloadedBytes > totalBytes) {
                        throw SyncException("Unexpected update asset size")
                    }
                    onProgress(downloadedBytes, totalBytes)
                    ensureActive()
                }
                if (downloadedBytes == 0L || (totalBytes > 0 && downloadedBytes != totalBytes)) {
                    throw SyncException("Incomplete update download")
                }
                val combined = ByteArray(downloadedBytes.toInt())
                var offset = 0
                for (chunk in allBytes) {
                    chunk.copyInto(combined, offset)
                    offset += chunk.size
                }
                platformMkdirsForPath(destPath)
                platformWriteAllBytes(destPath, combined)
                true
            }
        } catch (e: Exception) {
            if (platformFileExists(destPath)) platformDeleteFile(destPath)
            if (e is CancellationException) throw e
            throw SyncException("下载失败：${e.message ?: "未知错误"}")
        }
    }

    private suspend fun applicationReleases(): List<Pair<ReleaseVersion, GitHubRelease>> {
        val releases = mutableListOf<Pair<ReleaseVersion, GitHubRelease>>()
        var page = 1
        do {
            val response = client.get(RELEASES_URL) {
                header(HttpHeaders.Accept, "application/vnd.github+json")
                parameter("per_page", 100)
                parameter("page", page++)
            }
            check(response.status.isSuccess()) { "GitHub releases HTTP ${response.status.value}" }
            json.decodeFromString<List<GitHubRelease>>(response.bodyAsText()).mapNotNullTo(releases) { release ->
                if (release.draft || release.prerelease || !release.tagName.startsWith("v")) {
                    null
                } else {
                    ReleaseVersion.parse(release.tagName.removePrefix("v"))?.let { it to release }
                }
            }
        } while (response.headers.getAll(HttpHeaders.Link).orEmpty().any { "rel=\"next\"" in it })
        return releases.sortedByDescending { it.first }
    }
}

private data class ReleaseVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<ReleaseVersion> {
    override fun compareTo(other: ReleaseVersion): Int =
        compareValuesBy(this, other, ReleaseVersion::major, ReleaseVersion::minor, ReleaseVersion::patch)

    companion object {
        private val stableVersion = Regex("""([0-9]+)\.([0-9]+)\.([0-9]+)""")

        fun parse(value: String): ReleaseVersion? {
            val match = stableVersion.matchEntire(value) ?: return null
            val (major, minor, patch) = match.destructured
            return ReleaseVersion(
                major.toIntOrNull() ?: return null,
                minor.toIntOrNull() ?: return null,
                patch.toIntOrNull() ?: return null,
            )
        }
    }
}

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAsset> = emptyList(),
) {
    fun assetsFor(platform: UpdatePlatform): List<UpdateAsset> {
        val version = tagName.removePrefix("v")
        val names = when (platform) {
            UpdatePlatform.ANDROID -> listOf("LumeCard-$tagName-release.apk")
            UpdatePlatform.DESKTOP -> listOf("LumeCard-$version.exe", "LumeCard-$version.msi", "LumeCard-$version-portable.zip")
        }
        val uploaded = assets.filter { it.state == "uploaded" && it.size > 0 && it.downloadUrl.startsWith("https://") }
            .associateBy { it.name }
        return names.mapNotNull { name -> uploaded[name]?.let { UpdateAsset(it.name, it.downloadUrl, it.size) } }
    }

    fun toUpdateInfo(assets: List<UpdateAsset>, hasUpdate: Boolean = false) = UpdateInfo(
        version = tagName.removePrefix("v"),
        downloadUrl = htmlUrl,
        releaseNotes = body.orEmpty(),
        publishedAt = publishedAt.orEmpty(),
        hasUpdate = hasUpdate,
        assets = assets,
    )
}

@Serializable
private data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0,
    val state: String = "",
)
