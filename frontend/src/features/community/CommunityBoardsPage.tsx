import { useCallback, useEffect, useState } from 'react'
import { communityApi, type Board } from '../../api/community'
import { messageOf } from '../../api/types'
import { ErrorRow } from '../../components/ErrorRow'
import { ListGroup, MenuRow } from '../../components/ListGroup'
import { SkeletonCards } from '../../components/Skeleton'
import { TabHeader } from '../../components/headers'
import { BOARD_INFO, communityBoardPath } from './constants'

type State = { status: 'loading' } | { status: 'ready'; boards: Board[] } | { status: 'error'; message: string }

/**
 * 커뮤니티 탭: 게시판 선택 (/community).
 * 내가 읽을 수 있는 게시판만 서버가 준다(design.md 3.1). 화면에서 역할로 다시 거르지 않는다.
 * 글은 읽을 수 있지만 글쓰기 권한이 없는 게시판(일반 사용자의 정보 게시판)은 "읽기만"을 붙인다.
 * 환자와 연결되지 않은 보호자도 들어오도록 RequireGuardianLink 밖에 둔다(Q6).
 */
export function CommunityBoardsPage() {
  const [state, setState] = useState<State>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    communityApi
      .listBoards()
      .then((boards) => !cancelled && setState({ status: 'ready', boards }))
      .catch((err) => !cancelled && setState({ status: 'error', message: messageOf(err, '게시판을 불러오지 못했어요') }))
    return () => {
      cancelled = true
    }
  }, [reloadKey])

  const retry = useCallback(() => {
    setState({ status: 'loading' })
    setReloadKey((k) => k + 1)
  }, [])

  return (
    <>
      <TabHeader title="커뮤니티" />
      <div className="flex flex-col gap-4 px-4 pt-1 pb-6">
        {state.status === 'loading' && <SkeletonCards count={3} height="h-13" />}
        {state.status === 'error' && <ErrorRow message={state.message} onRetry={retry} />}
        {state.status === 'ready' && (
          <ListGroup label="게시판">
            {state.boards.map(({ board, canWrite }) => (
              <MenuRow
                key={board}
                to={communityBoardPath(board)}
                icon={BOARD_INFO[board].icon}
                label={BOARD_INFO[board].label}
                value={canWrite ? undefined : '읽기만'}
              />
            ))}
          </ListGroup>
        )}
      </div>
    </>
  )
}
