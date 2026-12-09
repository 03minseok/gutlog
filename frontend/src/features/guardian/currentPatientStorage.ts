const KEY = 'gutlog.currentPatientId'

/**
 * 보호자가 마지막으로 보던 환자 id. 새로고침해도 같은 환자를 보도록 localStorage에 둔다.
 * 로그아웃하면 지운다. 저장소 접근이 막혀도 앱이 멈추지 않게 예외를 삼킨다. (tokenStorage와 같은 방식)
 */
export const currentPatientStorage = {
  get(): number | null {
    try {
      const value = Number(localStorage.getItem(KEY))
      return Number.isInteger(value) && value > 0 ? value : null
    } catch {
      return null
    }
  },
  set(patientId: number) {
    try {
      localStorage.setItem(KEY, String(patientId))
    } catch {
      // 저장 실패 시 새로고침하면 첫 번째 환자로 돌아간다.
    }
  },
  clear() {
    try {
      localStorage.removeItem(KEY)
    } catch {
      // 무시
    }
  },
}
