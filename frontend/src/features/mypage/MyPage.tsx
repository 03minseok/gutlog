import { useAuth } from '../../auth/AuthContext'
import { Button } from '../../components/Button'
import { ListGroup, MenuRow } from '../../components/ListGroup'
import { TabHeader } from '../../components/headers'
import { ADMIN_MEDICINES_PATH, ADMIN_REPORTS_PATH } from '../admin/constants'
import { GUARDIAN_PATIENTS_PATH, MY_GUARDIAN_PATH } from '../guardian/paths'
import { useMyMedicinesSheet } from '../medication/useMyMedicinesSheet'
import { IBD_TYPE_OPTIONS, ROLE_OPTIONS } from '../user/constants'

/**
 * 마이페이지. 내 정보(/me) 카드 + 설정 메뉴 묶음(ListGroup 한 장) + 로그아웃.
 * 메뉴: 내 약 관리(아래에서 올라오는 시트), (환자만) 보호자 연결, (보호자만) 연결된 환자, (관리자만) 약 관리.
 */
export function MyPage() {
  const { user, logout } = useAuth()
  const { openSheet, sheet } = useMyMedicinesSheet()
  const roleLabel = ROLE_OPTIONS.find((r) => r.value === user?.role)?.label
  const ibdLabel = IBD_TYPE_OPTIONS.find((t) => t.value === user?.ibdType)?.label
  // 보호자는 자기 약이 없어서 내 약 관리를 두지 않는다. (환자의 약은 기록 탭 복약에서 본다)
  const hasOwnMedicines = user !== null && user.role !== 'GUARDIAN'

  return (
    <>
      <TabHeader title="마이페이지" />
      <div className="flex flex-col gap-4 px-4 pt-1 pb-6">
        {user && (
          <section className="flex flex-col gap-1 rounded-card border border-gray-200 bg-white p-4">
            <p className="text-section font-bold">{user.nickname}</p>
            <p className="text-label font-medium text-gray-500">
              {user.username} · {roleLabel}
              {ibdLabel && ` · ${ibdLabel}`}
            </p>
          </section>
        )}
        <ListGroup label="메뉴">
          {hasOwnMedicines && <MenuRow icon="medication" label="내 약 관리" onClick={openSheet} haspopup="dialog" />}
          {user?.role === 'PATIENT' && <MenuRow to={MY_GUARDIAN_PATH} icon="supervisor_account" label="보호자 연결" />}
          {user?.role === 'GUARDIAN' && <MenuRow to={GUARDIAN_PATIENTS_PATH} icon="supervisor_account" label="연결된 환자" />}
          {user?.authority === 'ADMIN' && <MenuRow to={ADMIN_MEDICINES_PATH} icon="admin_panel_settings" label="약 관리 (관리자)" />}
          {user?.authority === 'ADMIN' && <MenuRow to={ADMIN_REPORTS_PATH} icon="flag" label="신고 관리 (관리자)" />}
        </ListGroup>
        <Button variant="outline" onClick={logout} className="w-full">
          로그아웃
        </Button>
      </div>
      {hasOwnMedicines && sheet}
    </>
  )
}
