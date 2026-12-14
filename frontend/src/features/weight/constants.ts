/** 체중 기록 화면 (추이 그래프 + 날짜별 목록). 기록 탭 체중 섹션·홈 체중 줄에서 들어온다. */
export const WEIGHT_PATH = '/weight'

/** 추이 기간 (오늘 포함 n일) */
export const WEIGHT_PERIODS = [
  { value: '7', label: '7일' },
  { value: '30', label: '30일' },
  { value: '90', label: '90일' },
] as const

export type WeightPeriod = (typeof WEIGHT_PERIODS)[number]['value']

export const DEFAULT_WEIGHT_PERIOD: WeightPeriod = '30'

export const WEIGHT_EMPTY_TEXT = '이 기간 체중 기록이 없어요'

export const WEIGHT_LOAD_ERROR = '체중 기록을 불러오지 못했어요'
