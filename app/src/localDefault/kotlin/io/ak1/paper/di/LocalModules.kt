package io.ak1.paper.di

import org.koin.core.module.Module

/**
 * Koin modules contributed by optional local-only modules (directories under
 * local-modules/, which are never part of the open-source repository). This
 * default — compiled only when no local module provides a bridge — contributes
 * nothing; the app is complete without them.
 */
val localIntegrationModules: List<Module> = emptyList()
