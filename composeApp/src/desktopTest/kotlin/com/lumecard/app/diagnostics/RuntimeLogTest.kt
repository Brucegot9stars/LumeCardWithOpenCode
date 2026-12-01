package com.lumecard.app.diagnostics

import com.lumecard.shared.data.BackupFieldException
import com.lumecard.shared.data.BackupValidationException
import com.lumecard.shared.data.SyncException
import java.nio.file.Files
import java.util.logging.Level
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RuntimeLogTest {
    @Test
    fun rotatesOldLogsAndKeepsRecentEntries() {
        val directory = Files.createTempDirectory("lumecard-log-test").toFile()
        try {
            RotatingRuntimeLog(directory, limitBytes = 256, fileCount = 3).use { log ->
                for (number in 1..40) {
                    log.write(Level.INFO, "entry=$number ${"例".repeat(15)}")
                }
                assertEquals(3, directory.listFiles { file -> file.name.endsWith(".log") }?.size)
                val recent = log.recent()
                assertTrue("entry=40 " in recent)
                assertFalse("entry=1 " in recent)
            }
            RotatingRuntimeLog(directory, limitBytes = 256, fileCount = 3).use { log ->
                assertTrue("entry=40 " in log.recent())
            }
        } finally {
            directory.listFiles().orEmpty().forEach { it.delete() }
            directory.delete()
        }
    }

    @Test
    fun detailsRetainStagesAndCausesWithoutLeakingPayloads() {
        val input = IllegalArgumentException("private encoded field")
        val error = SyncStageException("data.upload.snapshot", BackupFieldException("Card.media", input))
        error.addSuppressed(SyncException("https://user:password@example.test", 403))
        error.addSuppressed(BackupValidationException("ReviewLog.cardId", "Missing card"))
        val details = formatFailure("WebDAV force upload", error)
        assertTrue("data.upload.snapshot" in details)
        assertTrue("Card.media" in details)
        assertTrue("HTTP 403" in details)
        assertTrue("[ReviewLog.cardId] Missing card" in details)
        assertTrue("Caused by: java.lang.IllegalArgumentException" in details)
        assertTrue("RuntimeLogTest" in details)
        assertFalse("private encoded field" in details)
        assertFalse("password" in details)
    }
}
