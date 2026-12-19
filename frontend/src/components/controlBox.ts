/**
 * 입력칸 틀의 테두리·focus 규칙. InputBox·TextArea·PickerField·Stepper·음식 칩 입력이 함께 쓴다.
 * 1.5px gray-400, radius 12, 흰 면. focus: sky-700 테두리 + 3px sky-100 링. 오류: error 테두리 + error-bg 링.
 */
export function controlBox(invalid = false): string {
  return (
    'rounded-control border-control bg-white transition-[border-color,box-shadow] ' +
    (invalid ? 'border-error focus-field-error' : 'border-gray-400 focus-field')
  )
}
