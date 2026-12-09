/** 체중 기록 관리 화면. 체중 카드가 홈에 있어 마이페이지 아래가 아니다. */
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
