import { Navigate, Outlet } from 'react-router'
import type { GuardianRecordType } from '../../api/guardian'
import { useRecordPermission } from './RecordOwnerContext'

interface RequireRecordPermissionProps {
  type: GuardianRecordType
  /** view: 보기만 이상(목록·상세) / edit: 수정 가능(입력 화면, 약 관리) */
  need: 'view' | 'edit'
  /** need가 edit인데 보기만일 때 갈 곳 (그 종류의 목록). 볼 수도 없으면 홈으로 간다. */
  fallback?: string
}

/**
 * 기록 화면 앞에 두는 가드. 내 기록이면 그대로 보여주고, 보호자는 보고 있는 환자의 공개 범위를 따른다.
 * 주소로 바로 들어온 경우와, 보는 중 공개 범위가 줄어든 경우(RecordOwnerProvider가 안내한 뒤) 모두 여기서 내보낸다.
 * 화면 흐름용이며 실제 검사는 백엔드가 404로 한다.
 */
export function RequireRecordPermission({ type, need, fallback = '/' }: RequireRecordPermissionProps) {
  const permission = useRecordPermission()(type)
  if (!permission.canView) return <Navigate to="/" replace />
  if (need === 'edit' && !permission.canEdit) return <Navigate to={fallback} replace />
  return <Outlet />
}
