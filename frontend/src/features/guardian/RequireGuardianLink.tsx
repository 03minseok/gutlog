import { useEffect, useRef } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { useAuth } from '../../auth/AuthContext'
import { FullScreenStatus } from '../../components/FullScreenStatus'
import { GUARDIAN_CONNECT_PATH } from './paths'
import { useRecordOwner } from './RecordOwnerContext'

/**
 * 로그인한 사람의 화면 앞에 두는 가드. (화면 흐름용이며 실제 권한 검사는 백엔드가 404로 한다)
 * - 내 정보(/me)를 받기 전에는 보호자인지 알 수 없어 "불러오는 중"을 보여준다.
 * - 보호자: 연결된 환자 목록을 받는 동안 "불러오는 중", 0명이면 어느 주소든 코드 입력 화면으로 보낸다.
 *   해제를 알아채려고 화면을 이동할 때와 앱으로 돌아올 때(다른 탭에서 복귀) 목록을 다시 받는다.
 *   다시 받는 동안에는 이전 목록으로 화면을 그대로 둔다.
 * - 환자·기타: 그대로 보여준다.
 */
export function RequireGuardianLink() {
  const { user, userLoadFailed, retryUser } = useAuth()
  const { patients, reloadPatients } = useRecordOwner()
  const location = useLocation()
  const isGuardian = user?.role === 'GUARDIAN'

  // 처음 들어올 때는 RecordOwnerProvider가 이미 받고 있으니, 주소가 바뀐 경우에만 다시 받는다.
  const lastPath = useRef(location.pathname)
  useEffect(() => {
    if (!isGuardian || lastPath.current === location.pathname) return
    lastPath.current = location.pathname
    reloadPatients()
  }, [isGuardian, location.pathname, reloadPatients])

  useEffect(() => {
    if (!isGuardian) return
    const onVisible = () => {
      if (document.visibilityState === 'visible') reloadPatients()
    }
    document.addEventListener('visibilitychange', onVisible)
    return () => document.removeEventListener('visibilitychange', onVisible)
  }, [isGuardian, reloadPatients])

  if (!user) {
    return <FullScreenStatus error={userLoadFailed ? '내 정보를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.' : null} onRetry={retryUser} />
  }
  if (!isGuardian) return <Outlet />

  if (!patients || patients.status === 'loading') return <FullScreenStatus />
  if (patients.status === 'error') return <FullScreenStatus error={patients.message} onRetry={reloadPatients} />
  if (patients.patients.length === 0) return <Navigate to={GUARDIAN_CONNECT_PATH} replace />
  return <Outlet />
}
