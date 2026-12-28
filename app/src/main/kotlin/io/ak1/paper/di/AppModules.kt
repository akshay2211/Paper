package io.ak1.paper.di

import io.ak1.paper.data.di.dataModule
import io.ak1.paper.domain.ai.AiService
import io.ak1.paper.domain.ai.NoOpAiService
import io.ak1.paper.domain.collab.CollabBackend
import io.ak1.paper.domain.collab.NoOpCollabBackend
import io.ak1.paper.domain.share.NoOpShareBackend
import io.ak1.paper.domain.share.ShareBackend
import io.ak1.paper.domain.sync.NoOpSyncBackend
import io.ak1.paper.domain.sync.SyncBackend
import io.ak1.paper.feature.home.homeModule
import io.ak1.paper.feature.note.noteModule
import io.ak1.paper.feature.search.searchModule
import org.koin.dsl.module
import kotlin.random.Random
import kotlin.random.nextInt

val utilsModule = module {
    factory { Random(System.currentTimeMillis()).nextInt(0..17) }
}

val syncModule = module {
    single<SyncBackend> { NoOpSyncBackend }
    // Open-source default; local modules override with real implementations.
    single<AiService> { NoOpAiService }
    // Sharing + live co-editing: no-op in OSS (share UI hides); a local module
    // contributes the server-backed implementations.
    single<ShareBackend> { NoOpShareBackend }
    single<CollabBackend> { NoOpCollabBackend }
}

// Local-only modules load last so they may override the no-op defaults.
val appModules = listOf(
    dataModule,
    utilsModule,
    homeModule,
    noteModule,
    searchModule,
    syncModule,
) + localIntegrationModules
