import { BrowserRouter, Navigate, Outlet, Route, Routes } from 'react-router'
import { AuthProvider } from './auth/AuthProvider'
import { GuestOnly, RequireAdmin, RequireAuth } from './auth/RequireAuth'
import { ToastProvider } from './components/toast/ToastProvider'
import { AdminMedicineFormPage } from './features/admin/AdminMedicineFormPage'
import { AdminMedicinesPage } from './features/admin/AdminMedicinesPage'
import { AdminReportsPage } from './features/admin/AdminReportsPage'
import { ADMIN_REPORTS_PATH } from './features/admin/constants'
import { BowelDetailPage } from './features/bowel/BowelDetailPage'
import { BowelFormPage } from './features/bowel/BowelFormPage'
import { CommunityBoardPage } from './features/community/CommunityBoardPage'
import { CommunityBoardsPage } from './features/community/CommunityBoardsPage'
import { CommunityPostFormPage } from './features/community/CommunityPostFormPage'
import { CommunityPostPage } from './features/community/CommunityPostPage'
import { COMMUNITY_PATH } from './features/community/constants'
import { GUARDIAN_CONNECT_PATH, GUARDIAN_PATIENTS_PATH, MY_GUARDIAN_PATH } from './features/guardian/paths'
import { GuardianConnectPage } from './features/guardian/GuardianConnectPage'
import { GuardianPatientsPage } from './features/guardian/GuardianPatientsPage'
import { MyGuardianPage } from './features/guardian/MyGuardianPage'
import { RecordOwnerProvider } from './features/guardian/RecordOwnerProvider'
import { RequireGuardianLink } from './features/guardian/RequireGuardianLink'
import { RequireRecordPermission } from './features/guardian/RequireRecordPermission'
import { HomePage } from './features/home/HomePage'
import { MealDetailPage } from './features/meal/MealDetailPage'
import { MealFormPage } from './features/meal/MealFormPage'
import { MedicationDetailPage } from './features/medication/MedicationDetailPage'
import { MyMedicinesPage } from './features/medication/MyMedicinesPage'
import { UserMedicineFormPage } from './features/medication/UserMedicineFormPage'
import { MyPage } from './features/mypage/MyPage'
import { RecordPage } from './features/record/RecordPage'
import { SleepDetailPage } from './features/sleep/SleepDetailPage'
import { StatsPage } from './features/stats/StatsPage'
import { LoginPage } from './features/user/LoginPage'
import { SignupPage } from './features/user/SignupPage'
import { WEIGHT_PATH } from './features/weight/constants'
import { WeightPage } from './features/weight/WeightPage'
import { FullScreenLayout, RecordFormLayout, TabLayout } from './layouts/TabLayout'

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <ToastProvider>
          <Routes>
            <Route element={<GuestOnly />}>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/signup" element={<SignupPage />} />
            </Route>

            <Route element={<RequireAuth />}>
              {/* 기록 화면이 볼 대상(나 또는 보호자가 고른 환자). 로그아웃하면 함께 사라진다. */}
              <Route
                element={
                  <RecordOwnerProvider>
                    <Outlet />
                  </RecordOwnerProvider>
                }
              >
                {/* 보호자의 초대 코드 입력: 연결 전에도 들어올 수 있어야 해서 아래 가드 밖에 둔다. */}
                <Route element={<FullScreenLayout />}>
                  <Route path={GUARDIAN_CONNECT_PATH} element={<GuardianConnectPage />} />
                </Route>

                {/* 커뮤니티: 환자와 연결되지 않은 보호자도 쓸 수 있어서(Q6) 아래 가드 밖에 두되 하단 탭은 보인다.
                    여기서 홈·기록 탭을 누르면 아래 가드가 지금처럼 코드 입력 화면으로 보낸다. */}
                <Route element={<TabLayout />}>
                  <Route path={COMMUNITY_PATH} element={<CommunityBoardsPage />} />
                  <Route path={`${COMMUNITY_PATH}/:board`} element={<CommunityBoardPage />} />
                  <Route path={`${COMMUNITY_PATH}/posts/:postId`} element={<CommunityPostPage />} />
                </Route>
                {/* 커뮤니티 글쓰기·수정: 기록 입력 화면과 같은 틀(흰 전체 화면 + 하단 탭) */}
                <Route element={<RecordFormLayout />}>
                  <Route path={`${COMMUNITY_PATH}/:board/new`} element={<CommunityPostFormPage />} />
                  <Route path={`${COMMUNITY_PATH}/posts/:postId/edit`} element={<CommunityPostFormPage />} />
                </Route>

                {/* 연결된 환자가 없는 보호자는 어디로 가든 코드 입력 화면으로 보낸다. */}
                <Route element={<RequireGuardianLink />}>
                  <Route element={<TabLayout />}>
                    <Route index element={<HomePage />} />
                    <Route path="/record" element={<RecordPage />} />
                    <Route path="/stats" element={<StatsPage />} />
                    <Route path="/mypage" element={<MyPage />} />
                    <Route path={MY_GUARDIAN_PATH} element={<MyGuardianPage />} />
                    <Route path={GUARDIAN_PATIENTS_PATH} element={<GuardianPatientsPage />} />
                    {/* 기록 종류별 상세. 보호자는 그 종류가 공개(보기만 이상)일 때만 들어온다. */}
                    <Route element={<RequireRecordPermission type="weight" need="view" />}>
                      <Route path={WEIGHT_PATH} element={<WeightPage />} />
                    </Route>
                    <Route element={<RequireRecordPermission type="meal" need="view" />}>
                      <Route path="/record/meal" element={<MealDetailPage />} />
                    </Route>
                    <Route element={<RequireRecordPermission type="bowel" need="view" />}>
                      <Route path="/record/bowel" element={<BowelDetailPage />} />
                    </Route>
                    <Route element={<RequireRecordPermission type="medication" need="view" />}>
                      <Route path="/record/medication" element={<MedicationDetailPage />} />
                    </Route>
                    <Route element={<RequireRecordPermission type="medication" need="edit" fallback="/record/medication" />}>
                      <Route path="/record/medication/medicines" element={<MyMedicinesPage />} />
                    </Route>
                    <Route element={<RequireRecordPermission type="sleep" need="view" />}>
                      <Route path="/record/sleep" element={<SleepDetailPage />} />
                    </Route>
                  </Route>
                  {/* 기록·약 입력 화면: 전체 화면이지만 하단 탭은 보인다. 보호자는 '수정 가능'일 때만 들어온다. */}
                  <Route element={<RecordFormLayout />}>
                    <Route element={<RequireRecordPermission type="meal" need="edit" fallback="/record/meal" />}>
                      <Route path="/record/meal/new" element={<MealFormPage />} />
                      <Route path="/record/meal/:id/edit" element={<MealFormPage />} />
                    </Route>
                    <Route element={<RequireRecordPermission type="bowel" need="edit" fallback="/record/bowel" />}>
                      <Route path="/record/bowel/new" element={<BowelFormPage />} />
                      <Route path="/record/bowel/:id/edit" element={<BowelFormPage />} />
                    </Route>
                    <Route element={<RequireRecordPermission type="medication" need="edit" fallback="/record/medication" />}>
                      <Route path="/record/medication/medicines/new" element={<UserMedicineFormPage />} />
                      <Route path="/record/medication/medicines/:id/edit" element={<UserMedicineFormPage />} />
                    </Route>
                  </Route>

                  <Route element={<RequireAdmin />}>
                    <Route element={<FullScreenLayout />}>
                      <Route path="/admin/medicines" element={<AdminMedicinesPage />} />
                      <Route path="/admin/medicines/new" element={<AdminMedicineFormPage />} />
                      <Route path="/admin/medicines/:id/edit" element={<AdminMedicineFormPage />} />
                      <Route path={ADMIN_REPORTS_PATH} element={<AdminReportsPage />} />
                    </Route>
                  </Route>
                </Route>
              </Route>
            </Route>

            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </ToastProvider>
      </AuthProvider>
    </BrowserRouter>
  )
}
