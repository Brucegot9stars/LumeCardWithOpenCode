package com.lumecard.app.diagnostics

import com.lumecard.app.platform.platformGetUserHome
import com.lumecard.shared.data.BackupFieldException
import com.lumecard.shared.data.BackupValidationException
import com.lumecard.shared.data.SyncException
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap
import java.util.logging.FileHandler
import java.util.logging.Formatter
import java.util.logging.Level
import java.util.logging.LogRecord
import kotlin.time.Clock

internal actual object RuntimeLog {
    private val writer by lazy {
        runCatching {
            platformGetUserHome()?.let { RotatingRuntimeLog(File(it, ".lumecard/logs")) }
        }.onFailure { System.err.println("[LumeCard] Runtime log unavailable: ${it.javaClass.simpleName}") }.getOrNull()
    }

    actual fun info(message: String) {
        writer?.write(Level.INFO, message)
    }

    actual fun failure(operation: String, error: Throwable): String {
        val details = formatFailure(operation, error)
        writer?.write(Level.WARNING, details) ?: System.err.println(details)
        return details
    }

    actual fun recent(): String = runCatching { writer?.recent().orEmpty() }.getOrDefault("").takeLast(128 * 1024)
}

internal class RotatingRuntimeLog(
    private val directory: File,
    limitBytes: Int = 256 * 1024,
    private val fileCount: Int = 4,
) : AutoCloseable {
    private val handler: FileHandler
    private val logFile = Regex("""lumecard-\d+\.log(?:\.\d+)?""")

    init {
        check(directory.isDirectory || directory.mkdirs()) { "Cannot create runtime log directory" }
        val directoryPattern = directory.absolutePath.replace("%", "%%")
        handler = FileHandler("$directoryPattern${File.separator}lumecard-%g.log", limitBytes, fileCount, true).apply {
            encoding = Charsets.UTF_8.name()
            formatter = object : Formatter() {
                override fun format(record: LogRecord): String =
                    "${Clock.System.now()} [${record.level.name}] ${record.message}\n"
            }
        }
    }

    fun write(level: Level, message: String) = handler.publish(LogRecord(level, message.take(64 * 1024)))

    fun recent(): String {
        handler.flush()
        val files = directory.listFiles { file -> file.isFile && logFile.matches(file.name) }.orEmpty()
            .sortedBy { it.lastModified() }.takeLast(fileCount)
        return files.mapNotNull { runCatching { it.readText(Charsets.UTF_8) }.getOrNull() }
            .filter { it.isNotBlank() }.joinToString("\n")
    }

    override fun close() = handler.close()
}

internal fun formatFailure(operation: String, error: Throwable): String = buildString {
    appendLine(operation)
    val visited = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
    fun appendError(problem: Throwable, prefix: String) {
        if (!visited.add(problem)) return
        append(prefix).append(problem.javaClass.name)
        // Decoder and HTTP-client messages may embed card data, response bodies, or URLs.
        when (problem) {
            is SyncStageException -> append(" [").append(problem.stage).append(']')
            is BackupFieldException -> append(" [").append(problem.field).append(']')
            is BackupValidationException -> append(" [").append(problem.field).append("] ").append(problem.reason)
            is SyncException -> problem.statusCode?.let { append(" [HTTP ").append(it).append(']') }
        }
        appendLine()
        problem.stackTrace.forEach { appendLine("    at $it") }
        problem.suppressed.forEach { appendError(it, "Suppressed: ") }
        problem.cause?.let { appendError(it, "Caused by: ") }
    }
    appendError(error, "")
}
