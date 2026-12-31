# 나의 일상 (myday) 작업 규칙

- 답변은 항상 한국어로.
- 특별한 말이 없으면 모든 요청은 이 저장소 패치이고, 고친 뒤 직접 `main`에 push한다.
- `firebase-config.js`는 주인이 말하기 전엔 건드리지 않는다.

## 버전
- 화면 버전 표시는 `index.html`의 `<span class="sync">… · V1.xx</span>`에 있다.
- 현재 V1.17. 앞으로 패치할 때마다 V1.18, V1.19, V1.20 … 처럼 소수점 뒤 숫자를 1씩 올린다 (V2.0으로 넘어가지 않는다).
- 커밋 메시지는 `V1.xx: 바뀐 내용` 형식.

## 구조 메모
- 앱 전체가 `index.html` 한 파일 (CSS, HTML, JS). 데이터는 Firebase(`users/{uid}/data/timetable`) + localStorage.
- 탭은 왼쪽 위 ☰ 메뉴(`#drawer`)에 있고, `VIEWS` 배열과 `setView()`로 전환한다.
- 생일은 `state.birthdays`(`{id,name,cal:"solar"|"lunar",m,d}`)에 있고 월간에만 보인다. 음력은 `index.html` 안의 표(`LUNAR`, 1999~2100년)와 `lunarOf()`로 계산한다.
- 챗봇 도구는 `CHAT_TOOLS` / `chatCheck()` / `chatRun()`에 정의돼 있다.

## 안드로이드 앱 (`widget/`)
- 본앱과 위젯이 한 앱에 들어 있다. 순수 Java, 외부 라이브러리 없음.
- 본앱: `MainActivity`가 `https://myday-85b07.web.app/?app=버전`을 크롬으로 전체 화면(TWA)에서 연다. 그래서 `index.html`만 고치면 APK를 다시 만들 필요가 없다. 주소창이 안 보이려면 `assetlinks.json`의 서명 값이 맞아야 하고, `firebase.json`의 rewrite가 `/.well-known/assetlinks.json`으로 연결한다.
- 위젯: 오늘 일정·플래너·내일 일정을 보여준다. 30분마다, 본앱을 잠깐 쓰고 나갈 때(오래 쓰면 앱이 얼어서 안 될 수 있음), 숨기기를 바꿀 때(`mydaywidget://sync`) 새로 고친다. 데이터는 읽기만 한다. 연결 상태·앱 업데이트 화면은 `SettingsActivity`.
- 웹앱 설정의 "위젯 연결"이 `intent://`로 로그인(refresh token)을 넘기고, 앱이 Keystore로 암호화해 보관한다.
- 숨기기·주인 구분 규칙은 `Lines.java`에 있다. `index.html`의 `visEvents()`/`visTasks()`를 바꾸면 같이 바꾼다.
- `widget/`을 고쳤을 때만 `widget/build.sh 1.xx`(웹앱과 같은 버전)로 다시 빌드해서 `widget/dist/`(APK, latest.json)를 함께 커밋한다. 설치된 앱은 main의 `latest.json`을 보고 업데이트한다.
- 서명 키는 `/mnt/project-files/widget-signing/`에 있다. 절대 저장소에 올리지 않고, 지우거나 새로 만들지 않는다 (바뀌면 기존 앱에 업데이트가 안 된다).
- Firebase Hosting 무료 요금제는 APK를 올리면 배포가 실패하므로 `firebase.json`의 ignore에서 `widget/**`를 빼지 않는다.
