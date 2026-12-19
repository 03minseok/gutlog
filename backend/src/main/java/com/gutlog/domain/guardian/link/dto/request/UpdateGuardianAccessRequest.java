package com.gutlog.domain.guardian.link.dto.request;

import com.gutlog.domain.guardian.link.entity.GuardianAccess;
import jakarta.validation.constraints.NotNull;

/**
 * 환자의 공개 범위 변경. 5개를 모두 보내는 전체 교체다. (design.md 3.1)
 * 값은 PRIVATE, VIEW, EDIT 중 하나다. 빠지면 400, 목록에 없는 값도 400이다.
 */
public record UpdateGuardianAccessRequest(
		@NotNull(message = "식사 공개 범위는 필수입니다.")
		GuardianAccess meal,

		@NotNull(message = "배변 공개 범위는 필수입니다.")
		GuardianAccess bowel,

		@NotNull(message = "복약 공개 범위는 필수입니다.")
		GuardianAccess medication,

		@NotNull(message = "체중 공개 범위는 필수입니다.")
		GuardianAccess weight,

		@NotNull(message = "수면 공개 범위는 필수입니다.")
		GuardianAccess sleep
) {
}
