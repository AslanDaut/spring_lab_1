# Reactive demo

This standalone Spring WebFlux app intentionally has no Spring MVC dependency. It listens on port 8081 and exposes three endpoints:

- `GET /slow` waits with `Mono.delay` without blocking a thread.
- `GET /blocking` calls `Thread.sleep` on the Reactor Netty event loop for comparison.
- `GET /blocking-fixed` moves the same blocking wait to `Schedulers.boundedElastic()`.

Run from the repository root with `./mvnw -f reactive-demo/pom.xml spring-boot:run`.
