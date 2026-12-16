package com.gutlog.global.config;

import com.gutlog.domain.guardian.access.interceptor.GuardianOwnRecordInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {
	private final GuardianOwnRecordInterceptor guardianOwnRecordInterceptor;

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		// 보호자는 자기 기록이 없다. 자기 기록 API는 404다. (design.md 4.3, Q10)
		// 약 검색(/api/medicines)과 보호자의 환자 기록 API(/api/guardian/**)는 대상이 아니다.
		registry.addInterceptor(guardianOwnRecordInterceptor)
				.addPathPatterns("/api/record/**", "/api/my-medicines", "/api/my-medicines/**");
	}
}
