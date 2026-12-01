package com.aloc.sai.dev;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// 부하 측정용 가짜 Expo 서버: 메시지마다 ok ticket을 주고, 실패율만큼 503을 준다.
class ExpoMockControllerTest {
    private static final List<Map<String, Object>> MESSAGES = List.of(
            Map.of("to", "ExponentPushToken[a]"), Map.of("to", "ExponentPushToken[b]"));

    @Test
    void 메시지마다_ok_ticket을_순서대로_돌려준다() throws Exception {
        ResponseEntity<Map<String, Object>> response = new ExpoMockController(0, 0).send(MESSAGES);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> tickets = (List<Map<String, Object>>) response.getBody().get("data");
        assertThat(tickets).hasSize(2).allSatisfy(ticket -> assertThat(ticket).containsEntry("status", "ok"));
    }

    @Test
    void 실패율이_1이면_항상_503이다() throws Exception {
        ResponseEntity<Map<String, Object>> response = new ExpoMockController(0, 1).send(MESSAGES);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void 설정한_만큼_늦게_응답한다() throws Exception {
        long start = System.nanoTime();

        new ExpoMockController(200, 0).send(MESSAGES);

        assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(200);
    }
}
