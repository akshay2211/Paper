package io.ak1.paper.di

import android.content.Context
import androidx.room.Room
import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.data.local.MIGRATION_1_2
import io.ak1.paper.data.local.MIGRATION_2_3
import io.ak1.paper.data.repository.DoodlesRepositoryImpl
import io.ak1.paper.data.repository.ImageRepositoryImpl
import io.ak1.paper.data.repository.LocalRepositoryImpl
import io.ak1.paper.data.repository.NotesRepositoryImpl
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.LocalRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.feature.home.homeModule
import io.ak1.paper.feature.note.noteModule
import io.ak1.paper.feature.search.searchModule
import org.koin.android.ext.koin.androidApplication
import org.koin.dsl.module
import kotlin.random.Random
import kotlin.random.nextInt

private fun buildDatabase(context: Context): AppDatabase =
    Room.databaseBuilder(context, AppDatabase::class.java, "database-paper")
        .fallbackToDestructiveMigration()
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .build()

val databaseModule = module {
    single { buildDatabase(androidApplication()) }
    single { get<AppDatabase>().noteDao() }
    single { get<AppDatabase>().doodleDao() }
    single { get<AppDatabase>().imageDao() }
    single { get<AppDatabase>().folderDao() }
}

val repositoryModule = module {
    single<LocalRepository> { LocalRepositoryImpl() }
    single<DoodlesRepository> { DoodlesRepositoryImpl(get()) }
    single<ImageRepository> { ImageRepositoryImpl(get()) }
    single<NotesRepository> { NotesRepositoryImpl(get(), get(), get()) }
}

val utilsModule = module {
    factory { Random(System.currentTimeMillis()).nextInt(0..17) }
}

val appModules = listOf(
    databaseModule,
    repositoryModule,
    utilsModule,
    homeModule,
    noteModule,
    searchModule,
)
