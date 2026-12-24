package yokai.util

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.transformLatest

/** Like [debounce], but the first value doesn't have to wait, as there's nothing before it to be replaced */
fun <T> Flow<T>.debounceAfterFirst(timeoutMillis: Long): Flow<T> = flow {
    var isFirst = true
    emitAll(
        debounce {
            if (isFirst) {
                isFirst = false
                0L
            } else {
                timeoutMillis
            }
        },
    )
}

/** Gives the last value at most once per [periodMillis]. Unlike [sample], it doesn't wake up while nothing changes */
fun <T> Flow<T>.atMostEvery(periodMillis: Long): Flow<T> = conflate().transform {
    emit(it)
    delay(periodMillis)
}

/** Holds the values that come while [condition] is false, and gives only the last of them once it's true */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> Flow<T>.holdUntil(condition: Flow<Boolean>): Flow<T> = transformLatest { value ->
    condition.first { it }
    emit(value)
}
