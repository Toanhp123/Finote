package io.github.toanhp123.finote.domain.common

interface TransactionRunner {
    /** One write transaction. An Err result or an exception rolls everything back. */
    suspend fun <T, E> write(block: suspend () -> Outcome<T, E>): Outcome<T, E>
}

/** A write transaction that no business rule refuses. */
suspend fun <T> TransactionRunner.commit(block: suspend () -> T): T =
    when (val result = write<T, Nothing> { Outcome.Ok(block()) }) {
        is Outcome.Ok -> result.value
        is Outcome.Err -> result.error
    }
