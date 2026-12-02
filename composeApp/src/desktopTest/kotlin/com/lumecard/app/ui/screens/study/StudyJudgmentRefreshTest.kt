package com.lumecard.app.ui.screens.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.model.ScreenModelStore
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import com.lumecard.shared.data.BackupRestoreService
import com.lumecard.shared.data.DataExport
import com.lumecard.shared.data.ExportCard
import com.lumecard.shared.data.ExportDeck
import com.lumecard.shared.data.ExportKnowledgeBase
import com.lumecard.shared.database.LumeCardDatabase
import com.lumecard.shared.di.sharedModule
import com.lumecard.shared.feature.quote.facade.QuoteFeature
import com.lumecard.shared.feature.quote.manager.IdleManager
import com.lumecard.shared.feature.quote.manager.QuoteDisplayController
import com.lumecard.shared.feature.quote.timer.StudyTimerManager
import com.lumecard.shared.model.Card
import com.lumecard.shared.repository.CardRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(InternalVoyagerApi::class, ExperimentalComposeUiApi::class)
class StudyJudgmentRefreshTest {
    @Test
    fun pendingRefreshLocksRatingAndChangedJudgmentClearsTheSubmittedAnswer() = withSession { study, cards ->
        study.revealAnswer(CARD_ID, true)
        assertEquals(true, study.judgmentAnswer.value)
        assertTrue(study.canRateCard(CARD_ID))

        cards.update(study.cards.value.single().copy(front = "A square has four sides.", back = "true"))
        study.refreshCard(CARD_ID)
        val pending = cards.reads.receive()
        assertEquals(CARD_ID, pending.cardId)
        assertEquals(StudyCardRefreshState.Loading, study.refreshState.value)
        assertFalse(study.canRateCard(CARD_ID))
        pending.resume.complete(Unit)
        study.refreshState.first { it == StudyCardRefreshState.Idle }

        assertEquals("A square has four sides.", study.cards.value.single().front)
        assertFalse(study.isFlipped.value)
        assertNull(study.judgmentAnswer.value)
        study.revealAnswer(CARD_ID, null)
        assertFalse(study.canRateCard(CARD_ID))
        study.revealAnswer(CARD_ID, false)
        assertEquals(false, study.judgmentAnswer.value)
        assertTrue(study.canRateCard(CARD_ID))
    }

    @Test
    fun failedRefreshBlocksRatingUntilAReadSuccessfullyRetries() = withSession { study, cards ->
        study.revealAnswer(CARD_ID, false)
        assertTrue(study.canRateCard(CARD_ID))

        cards.update(study.cards.value.single().copy(explanation = "A square is a quadrilateral."))
        study.refreshCard(CARD_ID)
        cards.reads.receive().resume.completeExceptionally(IllegalStateException("Test refresh read failure"))
        val failure = study.refreshState.first { it is StudyCardRefreshState.Failed }
        assertEquals(CARD_ID, assertIs<StudyCardRefreshState.Failed>(failure).cardId)
        assertFalse(study.canRateCard(CARD_ID))

        study.retryRefresh()
        val retry = cards.reads.receive()
        assertEquals(CARD_ID, retry.cardId)
        assertFalse(study.canRateCard(CARD_ID))
        retry.resume.complete(Unit)
        study.refreshState.first { it == StudyCardRefreshState.Idle }

        assertEquals("A square is a quadrilateral.", study.cards.value.single().explanation)
        assertNull(study.judgmentAnswer.value)
        assertFalse(study.canRateCard(CARD_ID))
    }

    private fun withSession(block: suspend (StudyViewModel, PausedCardRepository) -> Unit) = runBlocking {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            LumeCardDatabase.Schema.create(driver)
            val database = LumeCardDatabase(driver)
            BackupRestoreService(database).replace(
                DataExport(
                    exportDate = DATE,
                    knowledgeBases = listOf(ExportKnowledgeBase("kb", "Study", createdAt = DATE, updatedAt = DATE)),
                    decks = listOf(ExportDeck(DECK_ID, "kb", "Geometry", null, "#4CAF50", "📚", createdAt = DATE, updatedAt = DATE)),
                    cards = listOf(
                        ExportCard(
                            CARD_ID, DECK_ID, "TRUE_FALSE", "A square has three sides.", "false",
                            explanation = "It has four sides.", tags = emptyList(), createdAt = DATE, updatedAt = DATE,
                        )
                    ),
                )
            )
            val app = koinApplication { modules(sharedModule, module { single { database } }) }
            try {
                val koin = app.koin
                val cards = PausedCardRepository(koin.get())
                val quotes = koin.get<QuoteFeature>()
                val screen = object : Screen {
                    override val key = "judgment-refresh-test"

                    @Composable
                    override fun Content() = Unit
                }
                try {
                    withContext(Dispatchers.Main.immediate) {
                        withTimeout(10_000) {
                            lateinit var study: StudyViewModel
                            val scene = ImageComposeScene(1, 1) {
                                val model = screen.rememberScreenModel {
                                    StudyViewModel(cards, koin.get(), koin.get(), koin.get(), quotes)
                                }
                                SideEffect { study = model }
                            }
                            try {
                                scene.render(0L).close()
                                study.loadCards(listOf(DECK_ID))
                                study.cards.first { it.isNotEmpty() }
                                block(study, cards)
                            } finally {
                                scene.close()
                                ScreenModelStore.onDispose(screen)
                            }
                        }
                    }
                } finally {
                    koin.get<QuoteDisplayController>().dispose()
                    koin.get<StudyTimerManager>().dispose()
                    koin.get<IdleManager>().dispose()
                }
            } finally {
                app.close()
            }
        } finally {
            driver.close()
        }
    }

    private class PausedCardRepository(private val delegate: CardRepository) : CardRepository by delegate {
        val reads = Channel<Read>(Channel.UNLIMITED)

        override suspend fun getById(id: String): Card? {
            val read = Read(id)
            reads.send(read)
            read.resume.await()
            return delegate.getById(id)
        }

        data class Read(val cardId: String, val resume: CompletableDeferred<Unit> = CompletableDeferred())
    }

    private companion object {
        const val CARD_ID = "judgment"
        const val DECK_ID = "deck"
        const val DATE = "2026-12-01T00:00:00Z"
    }
}
