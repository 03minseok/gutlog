import { useCallback, useRef, useState } from 'react'
import { myGuardianApi, type GuardianAccess, type GuardianConsent } from '../../api/guardian'
import { ApiError, isNotFound, messageOf } from '../../api/types'
import { Button } from '../../components/Button'
import { ChangedMark } from '../../components/ChangedMark'
import { FieldHint } from '../../components/FieldHint'
import { Icon } from '../../components/Icon'
import { SegmentedControl } from '../../components/SegmentedControl'
import { useToast } from '../../components/toast/ToastContext'
import { ACCESS_LEVEL_OPTIONS, ACCESS_RECORD_TYPES, isAccessChanged } from './access'
import { GuardianConsentSheet } from './GuardianConsentSheet'

interface GuardianAccessSectionProps {
  /** 서버에 저장된 공개 범위 */
  access: GuardianAccess
  guardianNickname: string
  /** 이번 연결의 건강정보 공개 동의. null이면 처음 공개할 때 동의 시트를 띄운다. */
  consent: GuardianConsent | null
  onSaved: (access: GuardianAccess) => void
  /** 동의를 기록했다(또는 서버에 동의가 없다는 걸 알았다: null). */
  onConsentChange: (consent: GuardianConsent | null) => void
  /** 저장하려는데 연결이 이미 해제돼 있었다(404). 연결 상태를 다시 받는다. */
  onLinkGone: () => void
}

/**
 * 기록 종류별 공개 범위 (비공개 · 보기만 · 수정 가능). 바꾼 뒤 "저장"을 눌러야 반영된다.
 * 건강정보를 여는 설정이라, 실수로 한 번 누른 것이 바로 공개되지 않게 저장 버튼을 따로 둔다.
 * 저장은 5종 전체 교체다. 저장 중에는 고르기와 버튼을 모두 막는다.
 * 이번 연결에서 동의 없이 하나라도 열려고 하면 먼저 동의 시트를 띄우고, 동의를 기록한 뒤 저장한다. (design.md 8장)
 * 전부 비공개로 저장할 때는 동의를 받지 않는다.
 */
export function GuardianAccessSection({
  access,
  guardianNickname,
  consent,
  onSaved,
  onConsentChange,
  onLinkGone,
}: GuardianAccessSectionProps) {
  const { showToast } = useToast()
  const [draft, setDraft] = useState<GuardianAccess>(access)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [consentOpen, setConsentOpen] = useState(false)
  const [consentError, setConsentError] = useState<string | null>(null)
  const changed = isAccessChanged(draft, access)
  const opens = ACCESS_RECORD_TYPES.some(({ type }) => draft[type] !== 'PRIVATE')

  // 시트의 닫기 참조가 바뀌면 시트가 포커스를 다시 잡으므로, 저장 중인지는 ref로 본다.
  const savingRef = useRef(false)
  const closeConsent = useCallback(() => {
    if (savingRef.current) return
    setConsentOpen(false)
    setConsentError(null)
  }, [])

  function save() {
    if (saving || !changed) return
    if (opens && !consent) {
      setError(null)
      setConsentOpen(true)
      return
    }
    void submit(false)
  }

  /** withConsent면 동의를 먼저 기록하고 공개 범위를 저장한다. */
  async function submit(withConsent: boolean) {
    savingRef.current = true
    setSaving(true)
    setError(null)
    setConsentError(null)
    let agreed = false
    try {
      if (withConsent) {
        onConsentChange(await myGuardianApi.agreeConsent())
        agreed = true
      }
      const saved = await myGuardianApi.updateAccess(draft)
      setDraft(saved)
      onSaved(saved)
      setConsentOpen(false)
      showToast('공개 범위를 저장했어요')
    } catch (err) {
      if (isNotFound(err)) {
        setConsentOpen(false)
        showToast('보호자 연결이 해제돼 있어요')
        onLinkGone()
      } else if (!withConsent && err instanceof ApiError && err.status === 409) {
        // 화면에는 동의가 있는데 서버에는 없다(그사이 해제 후 다시 연결). 동의를 다시 받는다.
        onConsentChange(null)
        setConsentOpen(true)
      } else if (withConsent && !agreed) {
        setConsentError(messageOf(err, '동의를 저장하지 못했어요. 다시 시도해 주세요.'))
      } else {
        // 동의는 저장됐고 공개 범위 저장만 실패했다. 시트를 닫고 다시 저장하게 한다.
        setConsentOpen(false)
        setError(messageOf(err, '공개 범위를 저장하지 못했어요. 다시 시도해 주세요.'))
      }
    } finally {
      savingRef.current = false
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
            <span className={`flex h-7 w-7 items-center justify-center rounded-inner ${box}`}>
              <Icon name={icon} size={16} />
            </span>
            <span className="text-body font-semibold">{label}</span>
            {draft[type] !== access[type] && <ChangedMark />}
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

      {consentOpen && (
        <GuardianConsentSheet
          guardianNickname={guardianNickname}
          pending={saving}
          error={consentError}
          onAgree={() => void submit(true)}
          onClose={closeConsent}
        />
      )}
    </section>
  )
}
