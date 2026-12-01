package com.lumecard.app.diagnostics

internal expect object RuntimeLog {
    fun info(message: String)
    fun failure(operation: String, error: Throwable): String
    fun recent(): String
}

internal class SyncStageException(val stage: String, cause: Throwable) : Exception(stage, cause)
