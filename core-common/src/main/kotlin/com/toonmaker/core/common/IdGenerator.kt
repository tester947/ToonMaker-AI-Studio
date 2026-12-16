package com.toonmaker.core.common

import java.util.UUID

fun interface IdGenerator {
    fun newId(): String

    companion object {
        val Random: IdGenerator = IdGenerator { UUID.randomUUID().toString() }
    }
}

/** Deterministic ids for tests: `prefix-1`, `prefix-2`, ... */
class SequentialIdGenerator(private val prefix: String = "id") : IdGenerator {
    private var next = 1
    override fun newId(): String = "$prefix-${next++}"
}
