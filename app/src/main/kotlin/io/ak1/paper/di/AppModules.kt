package io.ak1.paper.di

import io.ak1.paper.data.di.dataModule
import io.ak1.paper.feature.home.homeModule
import io.ak1.paper.feature.note.noteModule
import io.ak1.paper.feature.search.searchModule
import org.koin.dsl.module
import kotlin.random.Random
import kotlin.random.nextInt

val utilsModule = module {
    factory { Random(System.currentTimeMillis()).nextInt(0..17) }
}

val appModules = listOf(
    dataModule,
    utilsModule,
    homeModule,
    noteModule,
    searchModule,
)
