package io.ak1.paper.di

import io.ak1.paper.data.di.dataModule
import org.koin.core.module.Module

actual val platformDataModules: List<Module> = listOf(dataModule)
