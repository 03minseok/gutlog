import { useEffect, useState } from 'react'

/** 환자의 보호자 연결 화면 (마이페이지 메뉴로 들어간다. Q16) */
export const MY_GUARDIAN_PATH = '/mypage/guardian'

/**
 * 서버 시각 'yyyy-MM-ddTHH:mm:ss(.SSS…)'을 기기 시간대의 Date로 읽는다. (서버는 시간대 없이 한국 시간으로 준다)
 * 소수 초 자릿수가 브라우저마다 다르게 해석되지 않도록 직접 나눠 읽고, 소수 초는 버린다.
 */
export function parseServerDateTime(value: string): Date | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})/.exec(value)
  if (!match) return null
  const [, y, mo, d, h, mi, s] = match.map(Number)
  return new Date(y, mo - 1, d, h, mi, s)
}

/** 남은 초 → '9:05' */
export function formatRemaining(seconds: number): string {
  const minutes = Math.floor(seconds / 60)
  return `${minutes}:${String(seconds % 60).padStart(2, '0')}`
}

/**
 * 만료 시각까지 남은 초. 1초마다 줄어들고, 0이면 만료다. expiresAt이 없으면 null.
 * 서버와 기기 시계가 다르면 그만큼 어긋난다. 실제 만료 판단은 서버가 한다(만료된 코드는 404).
 * 1초 미만이 남으면 0(만료)으로 보여서, 화면이 서버보다 늦게 만료를 알리지 않는다.
 */
export function useRemainingSeconds(expiresAt: string | null): number | null {
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    if (expiresAt === null) return
    const tick = () => setNow(Date.now())
    // 새 코드를 받은 직후에도 바로 현재 시각으로 계산한다.
    const first = setTimeout(tick, 0)
    const timer = setInterval(tick, 1000)
    return () => {
      clearTimeout(first)
      clearInterval(timer)
    }
  }, [expiresAt])

  if (expiresAt === null) return null
  const end = parseServerDateTime(expiresAt)
  if (!end) return 0
  return Math.max(0, Math.floor((end.getTime() - now) / 1000))
}
