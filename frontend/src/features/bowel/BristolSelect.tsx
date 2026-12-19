import { useId } from 'react'
import type { BristolType } from '../../api/bowel'
import { OptionList } from '../../components/OptionList'
import { BRISTOL_OPTIONS } from './constants'

interface BristolSelectProps {
  value: BristolType | null
  onChange: (value: BristolType) => void
}

const OPTIONS = BRISTOL_OPTIONS.map((option) => ({ value: option.value, title: option.type, description: option.description }))

/** 배변 형태 — 1형부터 7형까지 세로 선택 목록(OptionList). 설명이 늘 보여 고르기 전에도 차이를 알 수 있다. 기본값 없음. */
export function BristolSelect({ value, onChange }: BristolSelectProps) {
  const labelId = useId()
  return (
    <div className="flex flex-col gap-2">
      <span id={labelId} className="text-body font-bold">
        배변 형태 <span className="ml-1 text-caption font-medium text-gray-500">브리스톨 척도</span>
      </span>
      <OptionList options={OPTIONS} value={value} onChange={onChange} labelledBy={labelId} />
    </div>
  )
}
