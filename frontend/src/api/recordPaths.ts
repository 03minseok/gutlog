/**
 * 기록 API 경로의 앞부분. 내 기록과 보호자가 보는 환자 기록은 요청·응답이 같고 경로 앞부분만 다르다. (design.md 3.3)
 * - record: 식사·배변·체중·수면·복약 기록 (`{record}/meal` 등)
 * - medicines: 복용 중인 약 (내 기록은 /my-medicines, 환자 기록은 .../medicines)
 * 약 검색(/medicines)은 둘이 같이 쓰므로 여기에 넣지 않는다.
 */
export interface RecordPaths {
  record: string
  medicines: string
}

export const MY_RECORD_PATHS: RecordPaths = {
  record: '/record',
  medicines: '/my-medicines',
}

/** 보호자가 보는 환자의 기록. 공개 범위가 맞지 않으면 모두 404다. */
export function patientRecordPaths(patientId: number): RecordPaths {
  const base = `/guardian/patients/${patientId}`
  return { record: `${base}/record`, medicines: `${base}/medicines` }
}
