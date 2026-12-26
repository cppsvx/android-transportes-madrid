package com.vxmad.transport.server.emtproxy

import kotlin.time.Clock

/** The app asks twice a minute for each stop on the screen. Several phones can share an address. */
private const val REQUESTS_PER_MINUTE = 60

/** Gives the app the real time of EMT without giving it the key (docs/DECISIONS.md, D14). */
fun main() {
    val proxy = createProxy(Configuration(System.getenv()), Clock.System, REQUESTS_PER_MINUTE)
    Runtime.getRuntime().addShutdownHook(Thread(proxy::close))
    proxy.start()
    println("Listening on port ${proxy.port}")
}

internal fun createProxy(configuration: Configuration, clock: Clock, requestsPerMinute: Int): EmtProxy {
    val budget = DailyBudget(configuration.dailyLimit, clock)
    val api = EmtApi(configuration.emtUrl, configuration.credentials, budget, clock)
    val cache = ArrivalsCache(clock, api::arrivals)
    return EmtProxy(
        port = configuration.port,
        rateLimiter = RateLimiter(requestsPerMinute, clock),
        clientAddressHeader = configuration.clientAddressHeader,
        arrivals = cache::get,
    )
}
