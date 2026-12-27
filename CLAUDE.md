# DaSell (다셀)

- 레포: 백엔드 https://github.com/DaSell-dev/Backend, 웹 프론트 https://github.com/DaSell-dev/Frontend (조직 DaSell-dev)
- 화면과 문서의 이름은 DaSell. 패키지, DB, 폴더처럼 코드에서 쓰는 이름만 소문자 dasell

- 기획, 정책, 설계의 원본은 노션: https://app.notion.com/p/4428d842fc0e81738f87e8e16a83765b
- DB 스키마의 원본은 src/main/resources/db/migration. 이미 적용된 파일은 고치지 않고 새 V 파일을 추가한다. 스키마가 바뀌면 노션 "ERD 설계"도 같이 고친다
- 돈은 원 단위 정수(BIGINT, long)만 쓴다
- 상태 변경은 `WHERE status = 기대 상태` 조건부 UPDATE로 한다
- 외부 API 호출은 DB 트랜잭션 밖에서 한다
- 토스페이먼츠 사양은 추측하지 않고 공식 문서를 확인한다
- Git 규칙 (RUON-BE와 같음)
  - 브랜치: main은 배포용, develop은 기능 통합. 작업은 `feat/#번호`, `fix/#번호`, `refactor/#번호`를 최신 develop에서 만든다
  - 이슈를 먼저 만든다. 제목 `[Feature]`·`[Bug]`·`[Refactor]`, 라벨 feature·bug·refactor (.github/ISSUE_TEMPLATE)
  - PR은 develop으로. 제목은 커밋 형식 `feat: ...`·`fix: ...`·`refactor: ...`, 본문 `## 개요 - close #번호` + `## 작업사항` (.github/PULL_REQUEST_TEMPLATE.md)
  - 병합은 Merge commit만 (저장소 설정에서 squash, rebase 꺼 둠)
  - 이슈, PR, 머지는 직접 gh 명령을 쓰지 않고 `scripts/gh_flow.py`로 한다. 제목·라벨·본문 틀은 템플릿에서 읽고, 사람은 제목과 항목만 넣는다
    - `python3 -I scripts/gh_flow.py issue feature|bug|refactor "제목" -s "한 줄 설명" -i "작업"...` → 이슈 생성 + 최신 develop에서 브랜치 생성
    - `python3 -I scripts/gh_flow.py pr "제목" -i "작업사항"...` → 현재 브랜치 번호로 `close #번호`, 라벨, `feat: 제목` 자동
    - `python3 -I scripts/gh_flow.py merge 번호` → develop 대상이고 CI가 통과한 PR만 Merge commit으로 머지
    - 제목과 항목은 명사형으로 짧게 쓴다. 예: '매물 등록 및 내 동네 반경 검색', '삭제 시 상태 조건부 UPDATE'. '~한다', '~했다' 문장체는 스크립트가 막는다
    - 템플릿 자리표시 문구를 바꾸면 이 스크립트도 같이 고친다 (안 맞으면 스크립트가 멈춘다)
- 이슈나 PR을 만들거나 고치면 바로 사용자에게 요약을 보고한다: 번호와 링크, 제목·라벨, 무엇을·왜, 바뀐 것, 확인한 것, 남은 것, 머지 여부
- 비밀값은 .env에만 둔다
- 작업이 끝나면 ~/wiki에 저장한다 (규칙은 ~/wiki/AGENTS.md)

## 기록 (필수)

현업 개발자가 보는 포트폴리오다. 핵심 기능은 아래까지 해야 끝난 것이다.

- 단순한 방식과 고친 방식을 같은 조건으로 재고 docs/records/README.md에 남긴다: 문제, 방법, 전후 표, 선택 이유, 한계, 다시 재는 명령
- 원본 출력은 docs/records/raw/에 그대로 둔다. 재지 않은 숫자는 쓰지 않는다
- 측정 숫자의 원본은 docs/records다. README와 위키는 링크와 한 줄 요약만 둔다
- 막혔던 문제는 그날 노션 "트러블슈팅 로그"에 적는다: 상황, 원인, 대안, 선택과 이유, 전후
