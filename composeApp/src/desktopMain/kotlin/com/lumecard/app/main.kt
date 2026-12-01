package com.lumecard.app

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.unit.dp
import com.lumecard.app.di.appModule
import com.lumecard.app.diagnostics.RuntimeLog
import com.lumecard.app.platform.getAppVersion
import org.jetbrains.skia.Image
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import java.io.PrintWriter
import java.io.StringWriter
import javax.swing.JOptionPane

fun main() {
    RuntimeLog.info("LumeCard ${getAppVersion()} started on Desktop")
    val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        RuntimeLog.failure("Uncaught Desktop exception", error)
        defaultHandler?.uncaughtException(thread, error)
    }
    launchDesktop()
}

private fun launchDesktop() = application {
    if (GlobalContext.getOrNull() == null) {
        try {
            startKoin { modules(appModule) }
        } catch (e: Exception) {
            RuntimeLog.failure("Desktop initialization", e)
            val sw = StringWriter()
            e.printStackTrace(PrintWriter(sw))
            val fullTrace = sw.toString()
            System.err.println("[LumeCard] FATAL: Koin initialization failed:\n$fullTrace")
            // Show the root cause (innermost exception) to avoid misleading
            // diagnosis from the outermost Koin wrapper message.
            var rootCause: Throwable? = e
            while (rootCause?.cause != null && rootCause.cause !== rootCause) {
                rootCause = rootCause.cause
            }
            val rootMsg = rootCause?.message ?: e.message
            JOptionPane.showMessageDialog(
                null,
                "LumeCard failed to start:\n\n$rootMsg\n\nFull error written to stderr.\nPlease check ~/.lumecard/ directory permissions.",
                "LumeCard - Startup Error",
                JOptionPane.ERROR_MESSAGE,
            )
            exitApplication()
        }
    }

    val iconBytes = object {}.javaClass.getResourceAsStream("/icon_512.png")?.readBytes()
    val icon = iconBytes?.let {
        BitmapPainter(Image.makeFromEncoded(it).toComposeImageBitmap())
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "LumeCard",
        state = rememberWindowState(width = 1024.dp, height = 768.dp),
        icon = icon
    ) {
        App()
    }
}
