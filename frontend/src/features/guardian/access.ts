import type { AccessLevel, GuardianAccess, GuardianPatient, GuardianRecordType } from '../../api/guardian'

/** 공개 범위 단계. 표시 순서 = 넓어지는 순서 */
export const ACCESS_LEVEL_OPTIONS: readonly { value: AccessLevel; label: string; description: string }[] = [
  { value: 'PRIVATE', label: '비공개', description: '보호자에게 보이지 않아요' },
  { value: 'VIEW', label: '보기만', description: '볼 수만 있어요' },
  { value: 'EDIT', label: '수정 가능', description: '대신 기록하고 고칠 수 있어요' },
]

/**
 * 공개 범위를 정하는 기록 종류. 순서는 기록 탭과 같고(식사·배변·복약·수면) 체중은 기록 탭에 없어 수면 앞에 둔다.
 * 아이콘 박스: 카테고리 색이 있는 종류는 *-bg 면, 없는 종류(체중·수면)는 gray-100 면.
 */
export const ACCESS_RECORD_TYPES: readonly { type: GuardianRecordType; label: string; icon: string; box: string }[] = [
  { type: 'meal', label: '식사', icon: 'restaurant', box: 'bg-meal-bg text-meal' },
  { type: 'bowel', label: '배변', icon: 'waves', box: 'bg-bowel-bg text-bowel' },
  { type: 'medication', label: '복약', icon: 'medication', box: 'bg-med-bg text-med' },
  { type: 'weight', label: '체중', icon: 'monitor_weight', box: 'bg-gray-100 text-gray-700' },
  { type: 'sleep', label: '수면', icon: 'bedtime', box: 'bg-gray-100 text-gray-700' },
]

/** 두 공개 범위가 하나라도 다른지 */
export function isAccessChanged(a: GuardianAccess, b: GuardianAccess): boolean {
  return ACCESS_RECORD_TYPES.some(({ type }) => a[type] !== b[type])
}

const LEVEL_RANK: Record<AccessLevel, number> = { PRIVATE: 0, VIEW: 1, EDIT: 2 }

/** 보던 환자의 연결이 해제됐거나 공개 범위가 줄었을 때 보호자에게 띄우는 안내창 내용 */
export interface AccessChangeNotice {
  /** unlinked: 확인하면 홈으로 / narrowed: 확인하면 지금 화면을 새로고침 */
  kind: 'unlinked' | 'narrowed'
  title: string
  description: string
}

/**
 * 보던 환자(before)와 다시 받은 같은 환자(after, 목록에 없으면 undefined)를 비교한다. 줄어든 게 없으면 null.
 * 넓어진 경우는 알리지 않는다(다음에 화면을 그릴 때 그냥 보인다).
 */
export function accessChangeNotice(before: GuardianPatient, after: GuardianPatient | undefined): AccessChangeNotice | null {
  if (!after) {
    return { kind: 'unlinked', title: `${before.nickname}님과의 연결이 해제됐어요`, description: '확인을 누르면 홈으로 돌아가요.' }
  }
  const narrowed = ACCESS_RECORD_TYPES.filter(({ type }) => LEVEL_RANK[after.access[type]] < LEVEL_RANK[before.access[type]])
  if (narrowed.length === 0) return null
  const what =
    narrowed.length > 1
      ? '기록 공개 범위가 줄었어요.'
      : (() => {
          const { type, label } = narrowed[0]
          const level = after.access[type]
          const levelLabel = ACCESS_LEVEL_OPTIONS.find((o) => o.value === level)?.label
          return `${label} 기록을 ${levelLabel}${level === 'PRIVATE' ? '로' : '으로'} 바꿨어요.`
        })()
  return {
    kind: 'narrowed',
    title: `${after.nickname}님이 공개 범위를 바꿨어요`,
    description: `${what} 확인을 누르면 바뀐 범위로 새로고침해요.`,
  }
}

/** 기록 한 종류에 대해 지금 대상(나 또는 보고 있는 환자)으로 할 수 있는 것 */
export interface RecordPermission {
  /** 조회 (보기만·수정 가능) */
  canView: boolean
  /** 등록·수정·삭제·복용 체크 (수정 가능) */
  canEdit: boolean
}

const FULL: RecordPermission = { canView: true, canEdit: true }

/** access가 null이면 내 기록이라 모두 할 수 있다. */
export function permissionOf(access: GuardianAccess | null, type: GuardianRecordType): RecordPermission {
  if (access === null) return FULL
  const level = access[type]
  return { canView: level !== 'PRIVATE', canEdit: level === 'EDIT' }
}
