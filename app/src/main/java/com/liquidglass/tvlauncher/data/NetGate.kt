package com.liquidglass.tvlauncher.data

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object NetGate {
    val executor: ExecutorService = Executors.newFixedThreadPool(2) { runnable ->
        Thread(runnable, "lg-net").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }
}
