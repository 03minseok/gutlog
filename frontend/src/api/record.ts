import { bowelApi, createBowelApi } from './bowel'
import { createMealApi, mealApi } from './meal'
import { createMedicationApi, medicationApi } from './medication'
import type { RecordPaths } from './recordPaths'
import { createSleepApi, sleepApi } from './sleep'
import { createWeightApi, weightApi } from './weight'

/** 한 사람(나 또는 보호자가 보는 환자)의 기록 API 묶음. 화면은 useRecordApi()로 받는다. */
export function createRecordApi(paths: RecordPaths) {
  return {
    meal: createMealApi(paths),
    bowel: createBowelApi(paths),
    medication: createMedicationApi(paths),
    weight: createWeightApi(paths),
    sleep: createSleepApi(paths),
  }
}

export type RecordApi = ReturnType<typeof createRecordApi>

/** 내 기록 API 묶음 */
export const MY_RECORD_API: RecordApi = {
  meal: mealApi,
  bowel: bowelApi,
  medication: medicationApi,
  weight: weightApi,
  sleep: sleepApi,
}
