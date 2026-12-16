package com.gutlog.domain.guardian.link.dto.response;

import com.gutlog.domain.guardian.link.entity.GuardianInviteCode;

import java.time.LocalDateTime;

public record InviteCodeResponse(
		String code,
		LocalDateTime expiresAt
) {
	public static InviteCodeResponse fromEntity(GuardianInviteCode inviteCode) {
		return new InviteCodeResponse(inviteCode.getCode(), inviteCode.getExpiresAt());
	}
}
