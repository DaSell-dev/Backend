# dasell

- 기획, 정책, 설계의 원본은 노션: https://app.notion.com/p/4428d842fc0e81738f87e8e16a83765b
- DB 스키마의 원본은 src/main/resources/db/migration. 이미 적용된 파일은 고치지 않고 새 V 파일을 추가한다. 스키마가 바뀌면 노션 "ERD 설계"도 같이 고친다
- 돈은 원 단위 정수(BIGINT, long)만 쓴다
- 상태 변경은 `WHERE status = 기대 상태` 조건부 UPDATE로 한다
- 외부 API 호출은 DB 트랜잭션 밖에서 한다
- 토스페이먼츠 사양은 추측하지 않고 공식 문서를 확인한다
- 이슈를 먼저 만들고 `feat/#번호-이름` 브랜치에서 작업한다. 이슈·PR은 .github 템플릿(Nubi-BE 형식)을 쓴다: 이슈 제목 `[Feature]`·`[Bug]`·`[Refactor]` + 라벨 feat·fix·refactor, PR 본문 `## 개요 - close #번호` + `## 작업사항`
- 이슈나 PR을 만들거나 고치면 바로 사용자에게 요약을 보고한다: 번호와 링크, 제목·라벨, 무엇을·왜, 바뀐 것, 확인한 것, 남은 것, 머지 여부
- 비밀값은 .env에만 둔다
- 작업이 끝나면 ~/wiki에 저장한다 (규칙은 ~/wiki/AGENTS.md)
