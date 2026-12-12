import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { setUnauthorizedHandler } from '../api/client'
import { userApi, type User } from '../api/user'
import { currentPatientStorage } from '../features/guardian/currentPatientStorage'
import { AuthContext, type AuthContextValue } from './AuthContext'
import { tokenStorage } from './tokenStorage'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() => tokenStorage.get())
  const [user, setUser] = useState<User | null>(null)
  // /me 요청 번호와, 실패한 요청 번호. 같으면 지금 실패한 상태다. retryUser()로 번호를 올려 다시 요청한다.
  const [meRequest, setMeRequest] = useState(0)
  const [failedMeRequest, setFailedMeRequest] = useState<number | null>(null)

  const clearSession = useCallback(() => {
    tokenStorage.clear()
    // 보호자가 보던 환자도 잊는다. (같은 기기에서 다른 계정으로 로그인할 때 남지 않게)
    currentPatientStorage.clear()
    setToken(null)
    setUser(null)
  }, [])

  // 401을 받으면(로그인 요청 제외) 로그인 상태를 비운다. → RequireAuth가 /login으로 보낸다.
  useEffect(() => {
    setUnauthorizedHandler(clearSession)
    return () => setUnauthorizedHandler(null)
  }, [clearSession])

  // 새로고침 등으로 토큰만 있고 내 정보가 없으면 /me로 복원한다.
  // 토큰이 만료됐으면 /me가 401 → 위 핸들러가 로그아웃 처리한다.
  useEffect(() => {
    if (!token || user) return
    let cancelled = false
    userApi
      .getMe()
      .then((me) => {
        if (!cancelled) setUser(me)
      })
      .catch(() => {
        // 401은 인터셉터가 처리한다. 네트워크 오류 등은 토큰을 유지하고, 화면이 "다시 시도"(retryUser)를 보여준다.
        if (!cancelled) setFailedMeRequest(meRequest)
      })
    return () => {
      cancelled = true
    }
  }, [token, user, meRequest])

  const retryUser = useCallback(() => setMeRequest((n) => n + 1), [])
  const userLoadFailed = token !== null && user === null && failedMeRequest === meRequest

  const login = useCallback(async (username: string, password: string) => {
    const { accessToken, user: me } = await userApi.login({ username, password })
    tokenStorage.set(accessToken)
    setToken(accessToken)
    setUser(me)
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({ isLoggedIn: token !== null, user, userLoadFailed, retryUser, login, logout: clearSession }),
    [token, user, userLoadFailed, retryUser, login, clearSession],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
