# Laboratory Work 13 — Evidence and measurements

## Scope and variant

Variant 1 was carried forward from the previous laboratory report. The supplied repository is an account-transfer application and has no `BookService`, loans, or overdue books. Therefore, the Caffeine example caches `AccountDto` values by account ID; the asynchronous loan confirmation is represented by a simulated confirmation notification; and the 30-second overdue report is adapted to a report of blocked accounts. These substitutions preserve the required Spring mechanisms while making the domain adaptation explicit.

## Verification

| Command | Result |
| --- | --- |
| `./mvnw -q verify` | 17 tests; 0 failures, 0 errors, 0 skipped. Includes the PostgreSQL/Testcontainers integration test. |
| `./mvnw -q -f reactive-demo/pom.xml package` | `BUILD SUCCESS`. |

Environment: macOS 27.0.0, Apple Silicon, 8 CPU cores, Eclipse Temurin Java 25.0.4.1. The main application and the independent WebFlux demo use Spring Boot 4.1.1. The reactive demo targets Java 21 bytecode and was built and run on Java 25.

## Cache, async work, and scheduler

- The `accounts` Caffeine cache is visible at `GET /actuator/caches`; cache hit/miss counters are available at `/actuator/metrics/cache.gets`.
- The first `GET /api/accounts/1` issues a SQL `SELECT`; a repeated GET is served from Caffeine without another account-table SELECT. `PUT /api/accounts/1` changes the owner and evicts that key; the next GET issues a new SELECT. Transfers evict both source and destination keys.
- A clean live run produced one miss after the first GET, one hit after the repeated GET, and a second miss after the update; the total was three cache lookups. The SQL log showed the initial SELECT, no SELECT for the repeated GET, then the update's SELECT/UPDATE and a fresh SELECT after eviction.
- `GET /api/lab13/async/13` returned in 0.021 s while the confirmation ran on `async-1`. The self-invocation demonstration, `/api/lab13/async/self/13`, took 2.013 s and logged the same `http-nio-8080-exec-*` caller thread, showing that `this.loanConfirmed(...)` bypasses the async proxy.
- The scheduler logs the blocked-account count on `sched-1` every 30 seconds. The demo database contained no blocked accounts, so the actual result was `0 blocked accounts`.

## Load-test method

`tools/lab13-load-test.py` uses Python's standard-library asyncio and persistent HTTP/1.1 connections. It opens the client sockets before sending requests so that the event-loop test measures request handling instead of churn from short-lived HTTP/1.0 connections. Each test used a 500-request warm-up at concurrency 50, followed by 2,000 measured requests at concurrency 200. The warm-up samples are excluded from the results below. The five implementations return the same fixed-size JSON response and simulate 300 ms of work.

For both MVC runs, `src/main/resources/application-perf.yml` sets Tomcat's platform-thread ceiling to 20. The platform run sets `SPRING_THREADS_VIRTUAL_ENABLED=false`; the virtual-thread run sets it to `true`. WebFlux runs independently on port 8081: `/slow` uses `Mono.delay`, `/blocking` calls `Thread.sleep` on the Reactor event loop, and `/blocking-fixed` moves that blocking work to `Schedulers.boundedElastic()`.

The same load command and request counts were used for each URL:

```sh
python3 tools/lab13-load-test.py --url http://localhost:8080/api/slow
python3 tools/lab13-load-test.py --url http://localhost:8081/slow
python3 tools/lab13-load-test.py --url http://localhost:8081/blocking
python3 tools/lab13-load-test.py --url http://localhost:8081/blocking-fixed
```

The MVC command was run once with each `SPRING_THREADS_VIRTUAL_ENABLED` value. The theoretical platform-thread ceiling is `20 / 0.300 s = 66.67 requests/s` by Little's Law.

## Results

| Implementation | Requests/s | p50 (ms) | p99 (ms) | Errors | Duration (s) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Spring MVC, 20 platform threads | 65.67 | 3043.80 | 3329.48 | 0 | 30.455 |
| Spring MVC, virtual threads | 638.21 | 309.27 | 337.07 | 0 | 3.134 |
| WebFlux, `Mono.delay` | 647.07 | 305.15 | 322.14 | 0 | 3.091 |
| WebFlux, blocking on event loop | 26.28 | 7299.43 | 14611.89 | 0 | 76.116 |
| WebFlux, blocking on `boundedElastic` | 252.77 | 611.84 | 1208.98 | 0 | 7.912 |

The platform-thread run reached 65.67 requests/s, close to the calculated 66.67 requests/s ceiling; its p50 response time was about 3.04 seconds at 200 concurrent requests. Virtual threads raised throughput to 638.21 requests/s, about 9.7 times the platform-thread result, while keeping p50 near the simulated 300 ms. WebFlux with `Mono.delay` reached 647.07 requests/s and a 322 ms p99 because its delay did not occupy a worker thread. Calling `Thread.sleep` on the Reactor event loop reduced throughput to 26.28 requests/s and raised p99 to 14.61 seconds. Moving the same wait to `boundedElastic` raised throughput to 252.77 requests/s and reduced p99 to 1.21 seconds, though it remained below the nonblocking `Mono.delay` case.

## Repository

Branch: `lab13` — https://github.com/AslanDaut/spring_lab_1/tree/lab13
