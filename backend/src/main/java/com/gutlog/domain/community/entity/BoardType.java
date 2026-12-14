package com.gutlog.domain.community.entity;

/**
 * 게시판 종류. 선언 순서가 게시판 목록 API의 순서다. (design.md 2장 enum, 5.1)
 * 자유게시판, 환자 게시판, 보호자 게시판, 정보 게시판, 질문 게시판
 */
public enum BoardType {
	FREE, PATIENT, GUARDIAN, INFO, QUESTION
}
