package kz.iitu.spring_lab_1.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;

@RestController
public class SlowController {
    @GetMapping("/api/slow")
    public ResponseEntity<Map<String, Object>> slow() throws InterruptedException {
        Thread.sleep(300);
        return ResponseEntity.ok()
                .header("X-Worker-Thread", Thread.currentThread().getName())
                .body(Map.of("ok", true, "delayMs", 300));
    }
}
