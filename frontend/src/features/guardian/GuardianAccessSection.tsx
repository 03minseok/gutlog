import { useState } from 'react'
import { myGuardianApi, type GuardianAccess } from '../../api/guardian'
import { isNotFound, messageOf } from '../../api/types'
import { Button } from '../../components/Button'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { SegmentedControl } from '../../components/SegmentedControl'
import { useToast } from '../../components/toast/ToastContext'
import { ACCESS_LEVEL_OPTIONS, ACCESS_RECORD_TYPES, isAccessChanged } from './access'

interface GuardianAccessSectionProps {
  /** 서버에 저장된 공개 범위 */
  access: GuardianAccess
  onSaved: (access: GuardianAccess) => void
  /** 저장하려는데 연결이 이미 해제돼 있었다(404). 연결 상태를 다시 받는다. */
  onLinkGone: () => void
}

/**
 * 기록 종류별 공개 범위 (비공개 · 보기만 · 수정 가능). 바꾼 뒤 "저장"을 눌러야 반영된다.
 * 건강정보를 여는 설정이라, 실수로 한 번 누른 것이 바로 공개되지 않게 저장 버튼을 따로 둔다.
 * 저장은 5종 전체 교체다. 저장 중에는 고르기와 버튼을 모두 막는다.
 */
export function GuardianAccessSection({ access, onSaved, onLinkGone }: GuardianAccessSectionProps) {
  const { showToast } = useToast()
  const [draft, setDraft] = useState<GuardianAccess>(access)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const changed = isAccessChanged(draft, access)

  async function save() {
    if (saving || !changed) return
    setSaving(true)
    setError(null)
    try {
      const saved = await myGuardianApi.updateAccess(draft)
      setDraft(saved)
      onSaved(saved)
      showToast('공개 범위를 저장했어요')
    } catch (err) {
      if (isNotFound(err)) {
        showToast('보호자 연결이 해제돼 있어요')
        onLinkGone()
      } else {
        setError(messageOf(err, '공개 범위를 저장하지 못했어요. 다시 시도해 주세요.'))
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <section aria-labelledby="guardian-access-title" className="flex flex-col gap-4 rounded-card border border-gray-200 bg-white p-4">
      <div className="flex flex-col gap-1.5">
        <h2 id="guardian-access-title" className="text-section font-bold">
          공개 범위
        </h2>
        <dl className="flex flex-col gap-0.5 text-label">
          {ACCESS_LEVEL_OPTIONS.map((level) => (
            <div key={level.value} className="flex gap-2">
              <dt className="w-16 flex-none font-semibold text-gray-700">{level.label}</dt>
              <dd className="text-gray-500">{level.description}</dd>
            </div>
          ))}
        </dl>
      </div>

      {ACCESS_RECORD_TYPES.map(({ type, label, icon, box }) => (
        <div key={type} className="flex flex-col gap-2">
          <div className="flex items-center gap-2">
            <span className={`flex h-7 w-7 items-center justify-center rounded-[8px] ${box}`}>
              <Icon name={icon} size={16} />
            </span>
            <span className="text-body font-semibold">{label}</span>
            {draft[type] !== access[type] && <span className="text-label font-medium text-sky-700">바뀜</span>}
          </div>
          <SegmentedControl
            label={`${label} 공개 범위`}
            options={ACCESS_LEVEL_OPTIONS}
            value={draft[type]}
            onChange={(level) => setDraft((prev) => ({ ...prev, [type]: level }))}
            disabled={saving}
          />
          {type === 'medication' && draft.medication === 'EDIT' && (
            <FieldHint>복용 체크와 약 등록·수정·중단까지 할 수 있어요</FieldHint>
          )}
        </div>
      ))}

      <Button onClick={save} disabled={saving || !changed}>
        {saving ? '저장 중…' : changed ? '저장' : '바꾼 내용이 없어요'}
      </Button>
      {error && <FieldHint tone="error">{error}</FieldHint>}
    </section>
  )
}
