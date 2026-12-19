import { useEffect } from 'react'

/**
 * 앱으로 돌아올 때(다른 탭·앱에서 복귀) refetch를 부른다.
 * 보던 글이 그사이 지워지거나 숨겨졌으면 다시 받을 때 404가 와서 알아챈다. 주기적으로 확인하지는 않는다.
 */
export function useRefetchOnVisible(refetch: () => void) {
  useEffect(() => {
    const onVisible = () => {
      if (document.visibilityState === 'visible') refetch()
    }
    document.addEventListener('visibilitychange', onVisible)
    return () => document.removeEventListener('visibilitychange', onVisible)
  }, [refetch])
}
