import { Navigate, useParams } from 'react-router'
import { EmptyState } from '../../components/EmptyState'
import { PageHeader } from '../../components/headers'
import { BOARD_INFO, COMMUNITY_PATH, isBoardType } from './constants'

/**
 * 게시판 하나의 글 목록 (/community/:board).
 * 글 목록·페이지 번호는 C11에서 만든다. 지금은 게시판 선택 화면에서 넘어올 자리만 둔다.
 * 주소의 게시판 값이 틀리면 게시판 선택 화면으로 보낸다.
 */
export function CommunityBoardPage() {
  const { board } = useParams()
  if (!isBoardType(board)) return <Navigate to={COMMUNITY_PATH} replace />

  return (
    <>
      <PageHeader title={BOARD_INFO[board].label} onBack={COMMUNITY_PATH} backLabel="게시판 목록으로 돌아가기" />
      <div className="px-4 pt-1 pb-6">
        <EmptyState icon="forum" message="글 목록은 준비 중이에요" />
      </div>
    </>
  )
}
