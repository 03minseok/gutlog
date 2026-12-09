import { api, unwrap } from './client'
import { MY_RECORD_PATHS, type RecordPaths } from './recordPaths'
import type { ApiResponse } from './types'

export interface Meal {
  id: number
  /** 'yyyy-MM-ddTHH:mm:ss' */
  eatenAt: string
  /** 서버가 공백·중복을 정리한 음식 이름 */
  foods: string[]
  /** 마지막으로 저장한 사람이 보호자면 true. 화면에는 "보호자 작성"으로 표시한다. */
  writtenByGuardian: boolean
}

/** 등록·수정 요청. 수정은 전체 교체다. */
export interface MealRequest {
  eatenAt: string
  foods: string[]
}

/** 내 음식 목록의 한 항목 */
export interface FoodName {
  name: string
}

/** 식사 기록 API. paths로 내 기록인지 환자 기록인지 정한다. */
export function createMealApi(paths: RecordPaths) {
  const base = `${paths.record}/meal`
  return {
    /** 지금까지 입력한 음식. 많이 먹은 순(같으면 이름순), 개수 제한 없음. 보호자는 '수정 가능'일 때만 받을 수 있다. */
    listFoods: () => unwrap(api.get<ApiResponse<FoodName[]>>(`${base}/foods`)),

    /** from·to('yyyy-MM-dd') 둘 다 포함. 먹은 시각 순서로 온다. */
    listByPeriod: (from: string, to: string) => unwrap(api.get<ApiResponse<Meal[]>>(base, { params: { from, to } })),

    get: (id: number) => unwrap(api.get<ApiResponse<Meal>>(`${base}/${id}`)),

    create: (body: MealRequest) => unwrap(api.post<ApiResponse<Meal>>(base, body)),

    update: (id: number, body: MealRequest) => unwrap(api.put<ApiResponse<Meal>>(`${base}/${id}`, body)),

    remove: (id: number) => unwrap(api.delete<ApiResponse<null>>(`${base}/${id}`)),
  }
}

export type MealApi = ReturnType<typeof createMealApi>

/** 내 식사 기록 */
export const mealApi = createMealApi(MY_RECORD_PATHS)
