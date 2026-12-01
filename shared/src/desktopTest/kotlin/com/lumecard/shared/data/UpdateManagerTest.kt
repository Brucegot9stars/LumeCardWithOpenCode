package com.lumecard.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateManagerTest {
    @Test
    fun androidSkipsSkillAndReleasesWithoutACompletedReleaseApk() = runBlocking {
        val releases = """[
            ${release("lumecard-deck-builder-v1.5.0", asset("lumecard-deck-builder-1.5.0.zip"))},
            ${release("v0.31.0", asset("LumeCard-0.31.0.exe"), asset("LumeCard-v0.31.0-debug.apk"))},
            ${release("v0.30.0", asset("LumeCard-v0.30.0-release.apk", "starter"))},
            ${release("v0.29.0", asset("LumeCard-v0.29.0-release.apk"))},
            ${release("v0.32.0", asset("LumeCard-v0.32.0-release.apk"), draft = true)},
            ${release("v0.33.0", asset("LumeCard-v0.33.0-release.apk"), prerelease = true)}
        ]"""
        HttpClient(MockEngine { respond(releases) }).use { client ->
            val manager = UpdateManager(client)
            val android = assertNotNull(manager.checkForUpdate("0.27.0", UpdatePlatform.ANDROID))
            assertEquals("0.29.0", android.version)
            assertTrue(android.hasUpdate)
            assertEquals(UpdateAsset("LumeCard-v0.29.0-release.apk", "https://example.test/LumeCard-v0.29.0-release.apk", 17), android.assets.single())
            assertFalse(assertNotNull(manager.checkForUpdate("0.29.0", UpdatePlatform.ANDROID)).hasUpdate)

            val desktop = assertNotNull(manager.checkForUpdate("0.27.0", UpdatePlatform.DESKTOP))
            assertEquals("0.31.0", desktop.version)
            assertEquals("LumeCard-0.31.0.exe", desktop.assets.single().name)
            assertEquals(listOf("0.31.0", "0.29.0"), manager.getReleaseHistory().map { it.version })
        }
    }

    @Test
    fun paginatesAndComparesVersionsNumerically() = runBlocking {
        val requestedPages = mutableListOf<String>()
        HttpClient(MockEngine { request ->
            val page = requireNotNull(request.url.parameters["page"])
            requestedPages += page
            assertEquals("/repos/Brucegot9stars/LumeCardWithOpenCode/releases", request.url.encodedPath)
            if (page == "1") {
                respond(
                    """[${release("v0.9.0", asset("LumeCard-v0.9.0-release.apk"))}]""",
                    headers = headersOf(HttpHeaders.Link, """<https://api.github.com/?page=2>; rel="next""""),
                )
            } else {
                respond("""[${release("v0.10.0", asset("LumeCard-v0.10.0-release.apk"))}]""")
            }
        }).use { client ->
            assertEquals("0.10.0", UpdateManager(client).checkForUpdate("0.9.0")?.version)
            assertEquals(listOf("1", "2"), requestedPages)
        }
    }

    @Test
    fun reportsNoUsableUpdateWhenOnlySkillsArePublishedOrGitHubFails() = runBlocking {
        val skill = release("lumecard-deck-builder-v1.0.0", asset("lumecard-deck-builder-1.0.0.zip"))
        HttpClient(MockEngine { respond("[$skill]") }).use { client ->
            assertNull(UpdateManager(client).checkForUpdate("0.28.0"))
        }
        HttpClient(MockEngine { respond("rate limited", HttpStatusCode.Forbidden) }).use { client ->
            assertNull(UpdateManager(client).checkForUpdate("0.28.0"))
        }
    }

    private fun release(
        tag: String,
        vararg assets: String,
        draft: Boolean = false,
        prerelease: Boolean = false,
    ): String = """{
        "html_url": "https://example.test/releases/$tag",
        "body": "Release notes\nSecond line",
        "assets": [${assets.joinToString()}],
        "tag_name": "$tag",
        "draft": $draft,
        "prerelease": $prerelease,
        "published_at": "2026-11-30T00:00:00Z"
    }"""

    private fun asset(name: String, state: String = "uploaded"): String =
        """{"name":"$name","state":"$state","size":17,"browser_download_url":"https://example.test/$name"}"""
}
