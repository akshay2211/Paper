package io.ak1.paper.di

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
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.random.Random
import kotlin.random.nextInt

val utilsModule = module {
    factory { Random.nextInt(0..17) }
}

val syncModule = module {
    single<SyncBackend> { NoOpSyncBackend }
    // Like SyncBackend: the open-source default; local modules override with
    // real implementations (server proxy / bring-your-own key).
    single<AiService> { NoOpAiService }
    // Sharing + live co-editing: open-source default is no-op (all share UI
    // hides); a local module contributes the server-backed implementations.
    single<ShareBackend> { NoOpShareBackend }
    single<CollabBackend> { NoOpCollabBackend }
}

/** Storage bindings: Room + DataStore on desktop/iOS, in-memory on the web. */
expect val platformDataModules: List<Module>

fun initPaperKoin() {
    startKoin {
        modules(
            // Local-only modules load last so they may override the no-op defaults.
            platformDataModules + listOf(
                utilsModule,
                noteModule,
                homeModule,
                searchModule,
                syncModule,
            ) + localIntegrationModules,
        )
    }
}
