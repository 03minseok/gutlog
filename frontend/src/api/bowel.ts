import { api, unwrap } from './client'
import { MY_RECORD_PATHS, type RecordPaths } from './recordPaths'
import type { ApiResponse } from './types'

/** 백엔드 enum BristolType과 같은 값 (브리스톨 대변 척도 1~7형) */
export type BristolType = 'TYPE_1' | 'TYPE_2' | 'TYPE_3' | 'TYPE_4' | 'TYPE_5' | 'TYPE_6' | 'TYPE_7'

export interface Bowel {
  id: number
  /** 'yyyy-MM-ddTHH:mm:ss' */
  bowelAt: string
  /** 혈변 여부 */
  bleeding: boolean
  bowelCondition: BristolType
  /** 0~10 */
  painLevel: number
  memo: string | null
  /** 마지막으로 저장한 사람이 보호자면 true. 화면에는 "보호자 작성"으로 표시한다. */
  writtenByGuardian: boolean
}

/** 등록·수정 요청. 수정은 전체 교체라 memo를 빼면(null) 지워진다. */
export interface BowelRequest {
  bowelAt: string
  bleeding: boolean
  bowelCondition: BristolType
  painLevel: number
  /** 최대 500자 */
  memo: string | null
}

/** 배변 기록 API. paths로 내 기록인지 환자 기록인지 정한다. */
export function createBowelApi(paths: RecordPaths) {
  const base = `${paths.record}/bowel`
  return {
    /** from·to('yyyy-MM-dd') 둘 다 포함. 배변 시각 순서로 온다. */
    listByPeriod: (from: string, to: string) => unwrap(api.get<ApiResponse<Bowel[]>>(base, { params: { from, to } })),

    get: (id: number) => unwrap(api.get<ApiResponse<Bowel>>(`${base}/${id}`)),

    create: (body: BowelRequest) => unwrap(api.post<ApiResponse<Bowel>>(base, body)),

    update: (id: number, body: BowelRequest) => unwrap(api.put<ApiResponse<Bowel>>(`${base}/${id}`, body)),

    remove: (id: number) => unwrap(api.delete<ApiResponse<null>>(`${base}/${id}`)),
  }
}

export type BowelApi = ReturnType<typeof createBowelApi>

/** 내 배변 기록 */
export const bowelApi = createBowelApi(MY_RECORD_PATHS)
