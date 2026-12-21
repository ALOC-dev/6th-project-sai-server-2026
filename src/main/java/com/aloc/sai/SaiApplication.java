package com.aloc.sai;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SaiApplication {

	// 서버 환경(UTC 등)과 관계없이 LocalDateTime.now() 등이 KST를 따르도록 JVM 기본 시간대를 고정한다.
	// main을 거치지 않는 테스트 컨텍스트에서도 적용되도록 클래스 초기화 시점에 설정한다.
	static {
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
	}

	public static void main(String[] args) {
		SpringApplication.run(SaiApplication.class, args);
	}

}
