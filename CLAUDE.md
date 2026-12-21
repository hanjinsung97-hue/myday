# 나의 일상 (myday) 작업 규칙

- 답변은 항상 한국어로.
- 특별한 말이 없으면 모든 요청은 이 저장소 패치이고, 고친 뒤 직접 `main`에 push한다.
- `firebase-config.js`는 주인이 말하기 전엔 건드리지 않는다.

## 버전
- 화면 버전 표시는 `index.html`의 `<span class="sync">… · V1.xx</span>`에 있다.
- 현재 V1.11. 앞으로 패치할 때마다 V1.11, V1.12, V1.13 … 처럼 소수점 뒤 숫자를 1씩 올린다 (V2.0으로 넘어가지 않는다).
- 커밋 메시지는 `V1.xx: 바뀐 내용` 형식.

## 구조 메모
- 앱 전체가 `index.html` 한 파일 (CSS, HTML, JS). 데이터는 Firebase(`users/{uid}/data/timetable`) + localStorage.
- 탭은 왼쪽 위 ☰ 메뉴(`#drawer`)에 있고, `VIEWS` 배열과 `setView()`로 전환한다.
- 챗봇 도구는 `CHAT_TOOLS` / `chatCheck()` / `chatRun()`에 정의돼 있다.
