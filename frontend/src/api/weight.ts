import { api, unwrap } from './client'
import { MY_RECORD_PATHS, type RecordPaths } from './recordPaths'
import type { ApiResponse } from './types'

/** 체중 기록. 날짜당 한 줄뿐이라 id 없이 날짜가 키다. */
export interface WeightRecord {
  /** 'yyyy-MM-dd' */
  date: string
  /** kg, 1.00 ~ 300.00, 소수점 둘째 자리까지 */
  weight: number
  /** 마지막으로 저장한 사람이 보호자면 true. 화면에는 "보호자 작성"으로 표시한다. */
  writtenByGuardian: boolean
}

/** 체중 기록 API. paths로 내 기록인지 환자 기록인지 정한다. */
export function createWeightApi(paths: RecordPaths) {
  const base = `${paths.record}/weight`
  return {
    /** from·to('yyyy-MM-dd') 둘 다 포함. 날짜순으로 온다. */
    listByPeriod: (from: string, to: string) =>
      unwrap(api.get<ApiResponse<WeightRecord[]>>(base, { params: { from, to } })),

    /** 그 날짜 기록이 없으면 만들고, 있으면 값을 바꾼다. 미래 날짜는 400. */
    save: (date: string, weight: number) => unwrap(api.put<ApiResponse<WeightRecord>>(`${base}/${date}`, { weight })),

    /** 그 날짜 기록이 없으면 404 */
    remove: (date: string) => unwrap(api.delete<ApiResponse<null>>(`${base}/${date}`)),
  }
}

export type WeightApi = ReturnType<typeof createWeightApi>

/** 내 체중 기록 */
export const weightApi = createWeightApi(MY_RECORD_PATHS)
