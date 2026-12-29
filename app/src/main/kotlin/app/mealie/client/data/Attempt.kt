package app.mealie.client.data

import kotlinx.coroutines.CancellationException

/**
 * Like [runCatching], but lets cancellation through. Use it around anything that suspends: a
 * cancelled request is not an error, and swallowing it keeps coroutines running for screens that
 * are long gone.
 */
inline fun <T> attempt(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
