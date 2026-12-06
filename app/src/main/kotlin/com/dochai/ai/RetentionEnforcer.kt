package com.dochai.ai

import com.dochai.data.di.IoDispatcher
import com.dochai.domain.history.ConversationRepository
import com.dochai.domain.log.ErrorReporter
import com.dochai.domain.settings.SettingsRepository
import com.dochai.domain.time.ClockProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies the History retention setting: on every start and whenever the setting changes, conversations older
 * than the chosen period are deleted. "Forever" and "Don't save" delete nothing here ("Don't save" only stops
 * new conversations being written; what is already saved is the user's to delete). WorkManager is deliberately
 * not used in Phase 1: a purge when the app is opened is enough, and WorkManager adds permissions.
 */
@Singleton
class RetentionEnforcer @Inject constructor(
    private val settings: SettingsRepository,
    private val conversations: ConversationRepository,
    private val clock: ClockProvider,
    private val errors: ErrorReporter,
    @IoDispatcher io: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + io)

    fun start() {
        scope.launch {
            settings.settings.map { it.retention.days }.distinctUntilChanged().collect { days ->
                if (days == null || days <= 0) return@collect
                try {
                    conversations.purgeOlderThan(clock.now().toEpochMilli() - TimeUnit.DAYS.toMillis(days.toLong()))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errors.record("retention.purge", e)
                }
            }
        }
    }
}
