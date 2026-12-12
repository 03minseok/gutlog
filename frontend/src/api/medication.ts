import { api, unwrap } from './client'
import { MY_RECORD_PATHS, type RecordPaths } from './recordPaths'
import type { ApiResponse } from './types'

// 백엔드 enum과 같은 값
export type DosageForm =
  | 'TABLET'
  | 'CAPSULE'
  | 'GRANULE'
  | 'ORAL_LIQUID'
  | 'SUPPOSITORY'
  | 'ENEMA'
  | 'SC_INJECTION'
  | 'IV_INJECTION'
export type MedicineCategory =
  | 'AMINOSALICYLATE'
  | 'CORTICOSTEROID'
  | 'IMMUNOMODULATOR'
  | 'BIOLOGIC'
  | 'JAK_INHIBITOR'
  | 'ANTI_TUBERCULOSIS'
  | 'OTHER'
export type ScheduleType = 'DAILY' | 'INTERVAL' | 'AS_NEEDED'

/** 약 마스터 (제품 + 제형 하나) */
export interface Medicine {
  id: number
  /** 성분명 */
  genericName: string
  /** 제품명 */
  brandName: string
  dosageForm: DosageForm
  /** 복용량 단위: 정, 캡슐, 포, mL, 개, 회 */
  doseUnit: string
  category: MedicineCategory
  /** 비활성 약은 검색·새 등록에서 빠지지만, 이미 복용 중인 사용자에게는 보인다. */
  active: boolean
}

/**
 * 내 복용 약. 복용 방식·횟수·간격·복용량·메모는 지금 적용 중인 일정 값이다.
 * (백엔드는 일정을 기간별로 따로 저장한다. 수정하면 오늘부터 새 일정, 지난 날짜는 그때 일정 그대로)
 */
export interface UserMedicine {
  id: number
  medicine: Medicine
  scheduleType: ScheduleType
  /** DAILY만 (1~6) */
  dailyDoseCount: number | null
  /** INTERVAL만 (2~180일) */
  intervalDays: number | null
  /** 1회 복용량. 단위는 medicine.doseUnit */
  doseAmount: number | null
  doseMemo: string | null
  /** 마지막으로 등록·수정한 사람이 보호자면 true. 화면에는 "보호자 작성"으로 표시한다. */
  writtenByGuardian: boolean
}

/**
 * 복용 약 등록·수정 요청. 수정은 전체 교체이고 medicineId는 보내지 않는다.
 * 복용 방식에 맞지 않는 값(예: AS_NEEDED에 dailyDoseCount)은 서버가 400으로 거절하므로 null로 보낸다.
 */
export interface UserMedicineRequest {
  scheduleType: ScheduleType
  dailyDoseCount: number | null
  intervalDays: number | null
  doseAmount: number | null
  doseMemo: string | null
}

/** 날짜별 복용 현황의 약 하나. 복용 방식·횟수·간격·복용량·메모는 "그 날짜에 적용된 일정" 값이다. */
export interface DailyMedicationItem {
  userMedicineId: number
  medicine: Medicine
  scheduleType: ScheduleType
  dailyDoseCount: number | null
  intervalDays: number | null
  doseAmount: number | null
  doseMemo: string | null
  /** 지금 끊은 상태. 체크·취소할 수 없다. */
  stopped: boolean
  /** 그날 체크한 회차. 같은 날 하루 복용 횟수를 줄였다면 범위 밖 회차도 들어 있다. (다른 날은 그날 일정 기준이라 범위 안) */
  takenDoses: number[]
  /** takenDoses 중 보호자가 마지막으로 체크한 회차 */
  guardianWrittenDoses: number[]
  /** INTERVAL만: 조회 날짜까지의 마지막 투여일 / 다음 예정일 ('yyyy-MM-dd') */
  lastTakenDate: string | null
  nextDueDate: string | null
}

export interface DailyMedication {
  date: string
  /** 홈 "오늘 복약 n/m": 그날 복용 중이던 DAILY 약의 회차만 센다. */
  dailyTakenCount: number
  dailyTotalCount: number
  /** 그날 복용 중이던 약 + 그날 기록이 있는 끊은 약 */
  medicines: DailyMedicationItem[]
}

export interface MedicationToggleResult {
  userMedicineId: number
  takenDate: string
  doseNumber: number
  /** 바뀐 뒤의 상태 */
  taken: boolean
}

/** 관리자 약 추가·수정 요청 */
export interface MedicineRequest {
  genericName: string
  brandName: string
  dosageForm: DosageForm
  category: MedicineCategory
}

/**
 * 복용 약과 복용 기록 API. paths로 내 기록인지 환자 기록인지 정한다.
 * 보호자는 복약 공개 범위가 '보기만'이면 조회만, '수정 가능'이면 약 등록·수정·중단과 체크도 할 수 있다.
 */
export function createMedicationApi(paths: RecordPaths) {
  const medicines = paths.medicines
  const record = `${paths.record}/medication`
  return {
    listMyMedicines: () => unwrap(api.get<ApiResponse<UserMedicine[]>>(medicines)),

    createMyMedicine: (body: UserMedicineRequest & { medicineId: number }) =>
      unwrap(api.post<ApiResponse<UserMedicine>>(medicines, body)),

    updateMyMedicine: (id: number, body: UserMedicineRequest) =>
      unwrap(api.put<ApiResponse<UserMedicine>>(`${medicines}/${id}`, body)),

    /** 복용 중단 (소프트 딜리트). 지난 복용 기록은 남는다. */
    removeMyMedicine: (id: number) => unwrap(api.delete<ApiResponse<null>>(`${medicines}/${id}`)),

    daily: (date: string) => unwrap(api.get<ApiResponse<DailyMedication>>(`${record}/daily`, { params: { date } })),

    /**
     * 체크 토글. 서버가 지금 상태를 보고 체크·취소를 정한다.
     * n회차 체크는 n-1회차가 체크돼 있어야 하고, 취소는 n+1회차가 체크돼 있지 않아야 한다.
     * 회차 상한은 그 날짜에 적용된 일정이 정한다. 그날 일정이 없으면(등록 전 날짜) 400 "그 날짜에는 복용 중인 약이 아닙니다.".
     */
    toggle: (userMedicineId: number, date: string, doseNumber: number) =>
      unwrap(api.post<ApiResponse<MedicationToggleResult>>(`${record}/${userMedicineId}/${date}/${doseNumber}/toggle`)),
  }
}

export type MedicationApi = ReturnType<typeof createMedicationApi>

/** 약 검색 + 내 복용 약·복용 기록 */
export const medicationApi = {
  /** 활성 약 검색. keyword가 없으면 활성 약 전체. 환자·보호자가 같이 쓴다. */
  searchMedicines: (keyword?: string) =>
    unwrap(api.get<ApiResponse<Medicine[]>>('/medicines', { params: keyword ? { keyword } : undefined })),

  ...createMedicationApi(MY_RECORD_PATHS),
}

/** /api/admin/** — ADMIN만. 일반 사용자는 403 */
export const adminMedicineApi = {
  /** 비활성 포함 전체 */
  list: () => unwrap(api.get<ApiResponse<Medicine[]>>('/admin/medicines')),

  create: (body: MedicineRequest) => unwrap(api.post<ApiResponse<Medicine>>('/admin/medicines', body)),

  update: (id: number, body: MedicineRequest) => unwrap(api.put<ApiResponse<Medicine>>(`/admin/medicines/${id}`, body)),

  deactivate: (id: number) => unwrap(api.patch<ApiResponse<Medicine>>(`/admin/medicines/${id}/deactivate`)),

  activate: (id: number) => unwrap(api.patch<ApiResponse<Medicine>>(`/admin/medicines/${id}/activate`)),
}
