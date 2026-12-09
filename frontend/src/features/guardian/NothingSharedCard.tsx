import { Icon } from '../../components/Icon'

/** 보호자가 보는 환자가 이 화면에 보여줄 종류를 모두 비공개로 둔 경우 (홈·기록 탭) */
export function NothingSharedCard({ nickname }: { nickname: string }) {
  return (
    <section className="flex flex-col items-center gap-2 rounded-card border border-gray-200 bg-white px-4 py-8 text-center">
      <Icon name="lock" size={28} className="text-gray-400" />
      <p className="text-body font-semibold">{nickname}님이 공개한 기록이 없어요</p>
      <p className="text-label text-gray-500">환자가 공개 범위를 바꾸면 여기에 보여요.</p>
    </section>
  )
}
