package com.aloc.sai.dev;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

// 부하 측정용 가짜 Expo Push 서버. 실제 Expo에 부하를 줄 수 없으므로 지연·장애를 여기서 주입한다.
// EXPO_PUSH_URI=http://localhost:8080/api/v1/dev/expo-mock/push/send 로 바꿔 쓴다.
// 지연(EXPO_MOCK_DELAY_MS)과 실패율(EXPO_MOCK_FAILURE_RATE, 0~1)은 환경 변수로 정한다. 실패면 HTTP 503을 준다.
@Hidden
@Profile("local")
@RestController
@RequestMapping("/api/v1/dev/expo-mock")
public class ExpoMockController {
    private final long delayMs;
    private final double failureRate;

    public ExpoMockController(@Value("${EXPO_MOCK_DELAY_MS:500}") long delayMs,
                              @Value("${EXPO_MOCK_FAILURE_RATE:0}") double failureRate) {
        this.delayMs = delayMs;
        this.failureRate = failureRate;
    }

    @PostMapping("/push/send")
    public ResponseEntity<Map<String, Object>> send(@RequestBody List<Map<String, Object>> messages) throws InterruptedException {
        if (delayMs > 0) {
            Thread.sleep(delayMs);
        }
        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("errors", List.of(Map.of("message", "mock failure"))));
        }
        List<Map<String, Object>> tickets = messages.stream()
                .map(message -> Map.<String, Object>of("status", "ok", "id", UUID.randomUUID().toString()))
                .toList();
        return ResponseEntity.ok(Map.of("data", tickets));
    }
}
