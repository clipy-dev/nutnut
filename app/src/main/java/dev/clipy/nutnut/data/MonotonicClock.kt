package dev.clipy.nutnut.data

import java.util.concurrent.atomic.AtomicLong

object MonotonicClock {
    private val last = AtomicLong(System.currentTimeMillis())

    fun next(): Long {
        while (true) {
            val current = last.get()
            val candidate = maxOf(System.currentTimeMillis(), current + 1)
            if (last.compareAndSet(current, candidate)) return candidate
        }
    }
}
