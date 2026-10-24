package com.flowtimer.sensor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher

class TestDispatcherProvider(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) {
    val io: CoroutineDispatcher get() = dispatcher
    val default: CoroutineDispatcher get() = dispatcher
    val main: CoroutineDispatcher get() = dispatcher
}