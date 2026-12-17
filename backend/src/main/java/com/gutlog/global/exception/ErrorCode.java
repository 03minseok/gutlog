package com.gutlog.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "U001", "사용자를 찾을 수 없습니다."),
    DUPLICATE_USERNAME(HttpStatus.CONFLICT, "U002", "이미 사용 중인 아이디입니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "U003", "아이디 또는 비밀번호가 올바르지 않습니다."),
    INVALID_DATE_RANGE(HttpStatus.BAD_REQUEST, "D001", "날짜 범위가 올바르지 않습니다."),

    MEAL_RECORD_NOT_FOUND(HttpStatus.NOT_FOUND, "M001", "식사 기록을 찾을 수 없습니다."),
    FOOD_NOT_FOUND(HttpStatus.NOT_FOUND, "F001", "음식을 찾을 수 없습니다."),

    BOWEL_RECORD_NOT_FOUND(HttpStatus.NOT_FOUND, "B001", "배변 기록을 찾을 수 없습니다."),

    WEIGHT_RECORD_NOT_FOUND(HttpStatus.NOT_FOUND, "W001", "체중 기록을 찾을 수 없습니다."),

    SLEEP_RECORD_NOT_FOUND(HttpStatus.NOT_FOUND, "SL001", "수면 기록을 찾을 수 없습니다."),

    FUTURE_DATE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "D002", "미래 날짜에는 기록할 수 없습니다."),

    MEDICINE_NOT_FOUND(HttpStatus.NOT_FOUND, "MD001", "약을 찾을 수 없습니다."),
    DUPLICATE_MEDICINE(HttpStatus.CONFLICT, "MD002", "이미 등록된 약입니다."),

    SCHEDULE_NOT_FOUND(HttpStatus.INTERNAL_SERVER_ERROR, "S001", "복용 일정을 찾을 수 없습니다."),
    NOT_IN_USE_ON_DATE(HttpStatus.BAD_REQUEST,"S002", "그 날짜에는 복용 중인 약이 아닙니다."),

    USER_MEDICINE_NOT_FOUND(HttpStatus.NOT_FOUND, "UM001", "복용 약을 찾을 수 없습니다."),
    DUPLICATE_USER_MEDICINE(HttpStatus.CONFLICT, "UM002", "이미 복용 중인 약입니다."),
    INVALID_DOSE_AMOUNT(HttpStatus.BAD_REQUEST, "UM003", "복용량이 올바르지 않습니다."),

    INVALID_DOSE_NUMBER(HttpStatus.BAD_REQUEST, "ML001", "복용 회차가 올바르지 않습니다."),
    DOSE_ORDER_CHECK(HttpStatus.BAD_REQUEST, "ML002", "이전 회차를 먼저 체크해 주세요."),
    DOSE_ORDER_UNCHECK(HttpStatus.BAD_REQUEST, "ML003", "다음 회차를 먼저 취소해 주세요."),
    STOPPED_MEDICINE(HttpStatus.BAD_REQUEST, "ML004", "복용을 중단한 약에는 기록할 수 없습니다."),

    GUARDIAN_LINK_NOT_FOUND(HttpStatus.NOT_FOUND, "G001", "연결 정보를 찾을 수 없습니다."),
    GUARDIAN_ALREADY_LINKED(HttpStatus.CONFLICT, "G002", "연결된 보호자를 해제한 뒤 코드를 발급해 주세요."),
    INVITE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "G003", "초대 코드가 올바르지 않거나 만료되었습니다."),
    INVITE_CODE_BLOCKED(HttpStatus.TOO_MANY_REQUESTS, "G004", "1분 뒤 다시 시도해 주세요."),
    GUARDIAN_PATIENT_LIMIT(HttpStatus.CONFLICT, "G005", "환자는 2명까지 연결할 수 있습니다."),
    PATIENT_ALREADY_LINKED(HttpStatus.CONFLICT, "G006", "이미 보호자가 연결된 환자입니다."),
    GUARDIAN_ACCESS_NOT_FOUND(HttpStatus.NOT_FOUND, "G007", "기록을 찾을 수 없습니다."),
    GUARDIAN_CONSENT_REQUIRED(HttpStatus.CONFLICT, "G008", "건강정보 공개에 동의한 뒤 기록을 공개할 수 있습니다."),
    CONSENT_DOCUMENT_OUTDATED(HttpStatus.BAD_REQUEST, "G009", "동의 문서가 바뀌었습니다. 새 문서를 확인해 주세요."),

    COMMUNITY_BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "CM001", "게시판을 찾을 수 없습니다."),
    COMMUNITY_POST_NOT_FOUND(HttpStatus.NOT_FOUND, "CM002", "게시글을 찾을 수 없습니다."),
    COMMUNITY_COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "CM003", "댓글을 찾을 수 없습니다."),
    COMMUNITY_REPLY_DEPTH(HttpStatus.BAD_REQUEST, "CM004", "답글에는 답글을 달 수 없습니다."),
    COMMUNITY_HIDDEN_CONTENT(HttpStatus.BAD_REQUEST, "CM005", "숨겨진 글이나 댓글에는 할 수 없는 작업입니다."),
    COMMUNITY_DUPLICATE_REPORT(HttpStatus.CONFLICT, "CM006", "이미 신고했습니다."),
    COMMUNITY_SELF_REPORT(HttpStatus.BAD_REQUEST, "CM007", "내 글이나 댓글은 신고할 수 없습니다."),
    COMMUNITY_REPORT_DETAIL_REQUIRED(HttpStatus.BAD_REQUEST, "CM008", "신고 사유를 입력해 주세요."),
    REPORT_TARGET_NOT_FOUND(HttpStatus.NOT_FOUND, "CM009", "처리할 신고를 찾을 수 없습니다."),
    COMMUNITY_ADMIN_REQUIRED(HttpStatus.FORBIDDEN, "CM010", "권한이 없습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
