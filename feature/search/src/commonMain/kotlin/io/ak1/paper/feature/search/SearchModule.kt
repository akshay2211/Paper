package io.ak1.paper.feature.search

import io.ak1.paper.feature.search.ask.AskViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val searchModule = module {
    viewModelOf(::SearchViewModel)
    viewModelOf(::AskViewModel)
}
