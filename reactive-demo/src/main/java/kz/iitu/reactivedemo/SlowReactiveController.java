package kz.iitu.reactivedemo;

import java.util.Map;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SlowReactiveController {
    @GetMapping("/slow")
    public Mono<ResponseEntity<Map<String, Object>>> slow() {
        return Mono.delay(java.time.Duration.ofMillis(300))
                .map(ignored -> response());
    }

    @GetMapping("/blocking")
    public Mono<ResponseEntity<Map<String, Object>>> blocking() throws InterruptedException {
        Thread.sleep(300);
        return Mono.just(response());
    }

    @GetMapping("/blocking-fixed")
    public Mono<ResponseEntity<Map<String, Object>>> blockingFixed() {
        return Mono.fromCallable(() -> {
                    Thread.sleep(300);
                    return response();
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    private ResponseEntity<Map<String, Object>> response() {
        return ResponseEntity.ok()
                .header("X-Worker-Thread", Thread.currentThread().getName())
                .body(Map.of("ok", true, "delayMs", 300));
    }
}
