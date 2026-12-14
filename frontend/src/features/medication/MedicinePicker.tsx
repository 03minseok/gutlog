import { useState } from 'react'
import type { Medicine } from '../../api/medication'
import { Field } from '../../components/Field'
import { Icon } from '../../components/Icon'
import { InputBox } from '../../components/InputBox'
import { StatusChip } from '../../components/StatusChip'
import { CATEGORY_LABEL, medicineTitle } from './constants'

interface MedicinePickerProps {
  /** 활성 약 전체 (화면 진입 시 한 번 받는다) */
  medicines: Medicine[]
  /** 이미 복용 중인 약 id. 같은 약을 두 번 등록할 수 없어서 고를 수 없게 한다. */
  takenIds: ReadonlySet<number>
  value: Medicine | null
  onChange: (medicine: Medicine | null) => void
}

/** 약 고르기: 성분명·제품명 일부로 거르고(서버 요청 없이), 고르면 선택한 약 카드로 바뀐다. */
export function MedicinePicker({ medicines, takenIds, value, onChange }: MedicinePickerProps) {
  const [query, setQuery] = useState('')

  if (value) {
    return (
      <div className="flex flex-col gap-2">
        <span className="text-body font-bold">약</span>
        <div className="flex items-center gap-2.5 rounded-control border-control border-sky-700 bg-sky-100 py-2.5 pr-1.5 pl-3">
          <Icon name="check_circle" size={20} filled className="flex-none text-sky-700" />
          <span className="flex min-w-0 flex-1 flex-col gap-0.5">
            <span className="truncate text-body font-bold text-ink">{medicineTitle(value)}</span>
            <span className="truncate text-label text-gray-700">
              {value.genericName} · {CATEGORY_LABEL[value.category]}
            </span>
          </span>
          <button
            type="button"
            onClick={() => onChange(null)}
            className="h-11 flex-none rounded-control px-3 text-label font-semibold text-sky-800 hover:bg-white/60"
          >
            변경
          </button>
        </div>
      </div>
    )
  }

  const keyword = query.trim().toLowerCase()
  const filtered = keyword
    ? medicines.filter((m) => m.genericName.toLowerCase().includes(keyword) || m.brandName.toLowerCase().includes(keyword))
    : medicines

  return (
    <Field label="어떤 약을 먹나요?" kind="question">
      <InputBox
        lead="search"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="성분명이나 제품명 (예: 메살라진, 펜타사)"
        autoComplete="off"
      />
      <ul role="listbox" aria-label="약 목록" className="flex max-h-[320px] flex-col overflow-y-auto rounded-card border-control border-gray-400 bg-white">
        {filtered.length === 0 && <li className="px-4 py-6 text-center text-label text-gray-500">찾는 약이 없어요</li>}
        {filtered.map((medicine) => {
          const taken = takenIds.has(medicine.id)
          return (
            <li key={medicine.id} className="border-b border-gray-200 last:border-b-0">
              <button
                type="button"
                role="option"
                aria-selected={false}
                disabled={taken}
                onClick={() => onChange(medicine)}
                className="flex min-h-12 w-full items-center gap-3 px-3.5 py-2 text-left hover:bg-gray-50 disabled:cursor-not-allowed disabled:hover:bg-transparent"
              >
                <span className="flex min-w-0 flex-1 flex-col gap-0.5">
                  <span className={`truncate text-body font-semibold ${taken ? 'text-gray-400' : 'text-ink'}`}>{medicineTitle(medicine)}</span>
                  <span className="truncate text-label text-gray-500">
                    {medicine.genericName} · {CATEGORY_LABEL[medicine.category]}
                  </span>
                </span>
                {taken && <StatusChip>복용 중</StatusChip>}
              </button>
            </li>
          )
        })}
      </ul>
    </Field>
  )
}
