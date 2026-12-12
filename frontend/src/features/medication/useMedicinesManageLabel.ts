import { useRecordOwnerName } from '../guardian/RecordOwnerContext'

/** 약 관리 버튼·화면·시트 제목. 보호자가 환자의 약을 관리할 때는 "내"를 빼고 "약 관리"다. */
export function useMedicinesManageLabel(): string {
  return useRecordOwnerName().name ? '약 관리' : '내 약 관리'
}
