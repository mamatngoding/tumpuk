package com.tumpuk.core.model

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Stable identifier seam so tests can be deterministic. */
interface IdGenerator {
  fun newId(): String
}

@OptIn(ExperimentalUuidApi::class)
object UuidGenerator : IdGenerator {
  override fun newId(): String = Uuid.random().toString()
}

/** Deterministic generator for tests and fixtures: `prefix-1`, `prefix-2`, ... */
class SequentialIdGenerator(private val prefix: String = "id") : IdGenerator {
  private var counter = 0
  override fun newId(): String = "$prefix-${++counter}"
}
