import { BottomSheet } from '../../components/BottomSheet'
import { MyMedicinesList } from './MyMedicinesPage'
import { useMedicinesManageLabel } from './useMedicinesManageLabel'

/**
 * 내 약 관리 시트 — 복약 상세에서 "약 관리"를 누르면 아래에서 올라온다. (BottomSheet)
 * 내용은 내 약 관리 화면과 같은 MyMedicinesList. 등록·수정 화면에 다녀오면 시트가 열린 채로 돌아온다.
 */
export function MyMedicinesSheet({ onClose }: { onClose: () => void }) {
  const title = useMedicinesManageLabel()
  return (
    <BottomSheet title={title} onClose={onClose}>
      <MyMedicinesList />
    </BottomSheet>
  )
}
