import { splitDateTime, todayParam } from '../../lib/date'

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

function parts(dateTime: string) {
  const { date, time } = splitDateTime(dateTime)
  const [y, m, d] = date.split('-').map(Number)
  return { date, time, y, m, d, weekday: WEEKDAYS[new Date(y, m - 1, d).getDay()] }
}

/** 목록의 작성 시각: 오늘이면 "13:05", 올해면 "12월 18일", 그 전이면 "2025. 12. 18." */
export function formatListTime(dateTime: string, today: string = todayParam()): string {
  const { date, time, y, m, d } = parts(dateTime)
  if (date === today) return time
  if (String(y) === today.slice(0, 4)) return `${m}월 ${d}일`
  return `${y}. ${m}. ${d}.`
}

/** 상세의 작성 시각: "12월 18일 (금) 13:05", 올해가 아니면 앞에 "2025년 " */
export function formatDetailTime(dateTime: string, today: string = todayParam()): string {
  const { time, y, m, d, weekday } = parts(dateTime)
  const year = String(y) === today.slice(0, 4) ? '' : `${y}년 `
  return `${year}${m}월 ${d}일 (${weekday}) ${time}`
}

/** 주소의 page 값. 1 이상의 정수가 아니면 1 (서버 int 범위를 넘지 않게 상한을 둔다) */
export function parsePage(value: string | null): number {
  if (!value || !/^\d{1,7}$/.test(value)) return 1
  return Math.max(1, Number(value))
}
