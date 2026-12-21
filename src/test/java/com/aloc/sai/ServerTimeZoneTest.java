package com.aloc.sai;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// JVM 전역 기본 시간대를 바꿨다 복원하므로, 병렬 실행 시 다른 테스트와 동시에 돌지 않게 한다.
@Isolated
@SpringBootTest
@ActiveProfiles("test")
class ServerTimeZoneTest {

	@Test
	void JVM_기본_시간대는_KST로_고정된다() {
		assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("Asia/Seoul"));
	}

	@Test
	void 서버_시간대가_UTC여도_애플리케이션을_띄우면_KST가_된다() throws Exception {
		TimeZone original = TimeZone.getDefault();
		try {
			TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
			// main 진입과 같은 경로: 클래스 초기화 블록을 새 클래스로더에서 다시 실행한다.
			ClassLoader loader = new java.net.URLClassLoader(
					new java.net.URL[] {SaiApplication.class.getProtectionDomain().getCodeSource().getLocation()},
					null);
			Class.forName(SaiApplication.class.getName(), true, loader);
			assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("Asia/Seoul"));
		} finally {
			TimeZone.setDefault(original);
		}
	}
}
