---
name: resume-community
description: 커뮤니티 기능 작업을 진행 노트에서 이어서 한 항목 진행한다.
disable-model-invocation: true
---

# 커뮤니티 작업 이어가기
## 진행 노트
!`cat docs/community/progress.md`
## 최근 커밋
!`git log --oneline -5`
## 순서
1. 위 진행 노트의 작성 규칙을 따른다. 작업 전에 docs/community/design.md를 읽는다.
2. docs/community/features.json에서 `passes: false`인 첫 항목 하나만 고른다.
3. 계획을 보여주고 확인받은 뒤 구현과 테스트를 만든다. 작업 중에는 이 기능과 관련된 테스트만 돌린다 (backend/에서 `./gradlew test --tests 'com.gutlog.domain.community.*'`). 테스트가 통과하면 `git add -A`로 스테이징한다. 아직 커밋하지 않는다.
4. **셀프 리뷰** (백엔드 항목만): 방금 바꾼 코드를 design.md 기준으로 직접 리뷰한다. 찾은 것은 노트에 적지 않고, 먼저 대화에 써서 개발자에게 보여준다. 이 단계에서는 고치지 않는다.
5. **리뷰어** (백엔드 항목만): 셀프 리뷰를 보여준 다음 code-reviewer 서브에이전트를 부른다. 넘기는 것은 "설계 문서: docs/community/design.md"와 "범위: git diff --cached" 두 줄뿐이다. 무엇을 구현했는지, 어디가 걱정되는지는 말하지 않는다. 리뷰어가 끝나면 셀프 리뷰와 리뷰어 결과를 함께 노트의 "셀프 리뷰"·"리뷰어" 칸에 적는다. 리뷰어 결과는 요약하지 않고 그대로 적는다.
6. **분류**: 두 리뷰의 지적을 하나씩 "진짜 문제 / 오탐 / 취향"으로 나눠 노트에 적는다. 애매한 것은 개발자에게 묻는다.
7. 진짜 문제를 고치고 관련 테스트를 다시 돌린다. 완료를 확인할 때 backend/에서 `./gradlew test`로 전체 테스트를 한 번 돌려 통과를 확인한다. 완료 조건을 다 채우면 `passes: true`로 바꾸고, 세션 기록을 남기고, 커밋한다.
8. 완료 조건을 다 못 채우고 끝나면 `passes`는 그대로 두고, 어디까지 했는지 노트에 남긴다.