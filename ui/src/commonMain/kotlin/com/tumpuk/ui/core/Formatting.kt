package com.tumpuk.ui.core

/**
 * Kept as a typealias-style facade over [com.tumpuk.core.domain.Formatting] so existing UI call
 * sites (`Formatting.timestamp(...)`) keep working while the implementation lives in `core` where
 * it can be unit-tested.
 */
typealias Formatting = com.tumpuk.core.domain.Formatting
