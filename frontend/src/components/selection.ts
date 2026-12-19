/**
 * "하늘 = 내가 고른 값" 규칙 (v3). 고르는 컨트롤(타일·목록·칩·숫자 척도)이 모두 같은 면·테두리를 쓴다.
 * - 비선택: 흰 면 + 1.5px gray-400(흰색 위 3.1:1) + 500
 * - 선택: sky-100 면 + 1.5px sky-700 + 700 (ink 글자 12.8:1)
 * 먹색 채움은 주 버튼과 달력의 "보고 있는 날"에만 쓴다.
 */
export function selectionTone(selected: boolean): string {
  return selected ? 'border-control border-sky-700 bg-sky-100 font-bold text-ink' : 'border-control border-gray-400 bg-white font-medium text-ink hover:border-ink'
}
