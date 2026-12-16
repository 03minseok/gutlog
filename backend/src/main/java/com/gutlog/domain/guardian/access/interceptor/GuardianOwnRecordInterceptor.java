package com.gutlog.domain.guardian.access.interceptor;

import com.gutlog.domain.guardian.access.GuardianAccessChecker;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 자기 기록 API(/api/record/**, /api/my-medicines/**)를 부르기 전에 보호자인지 확인한다. (G09)
 * 등록 경로는 WebConfig에 있다. 판단은 GuardianAccessChecker.checkOwnRecordAccess가 한다.
 * 여기서 던진 BusinessException은 컨트롤러 예외와 똑같이 GlobalExceptionHandler가 공통 응답으로 바꾼다.
 */
@Component
@RequiredArgsConstructor
public class GuardianOwnRecordInterceptor implements HandlerInterceptor {
	private final GuardianAccessChecker guardianAccessChecker;

	// 요청한 사용자가 자기 기록 API를 쓸 수 있는지 확인한다. 막히면 예외, 통과면 true
	// design.md 4.3, Q10
	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof Long userId) {
			guardianAccessChecker.checkOwnRecordAccess(userId);
		}
		return true;
	}
}
