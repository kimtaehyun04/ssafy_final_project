# 방보다 프론트엔드 (Vue 3 기본 세팅)

WBS 2.4 "Vue 기본 세팅" 결과물이에요. 화면은 아직 빈 껍데기이고, **주소(라우터) · 서버 통신(axios) · 로그인 토큰 처리 · Google 로그인**까지 들어 있어요.

- Vue 3 + Vite + Vue Router 4 + Pinia 3 + axios
- 기준 문서: REST API 명세 v1.2 (12/07), 요구 기능 명세서, 12/04 와이어프레임

## 1. 실행 방법

준비물: [Node.js](https://nodejs.org) 20 이상 (LTS 버전 설치하면 됨)

```bash
cd bangboda-front
npm install            # 처음 한 번만. 필요한 라이브러리 설치 (node_modules 폴더가 생김)
cp .env.example .env   # 이미 .env 가 있으면 생략. 윈도우는 파일을 복사해서 이름만 .env 로 바꾸면 됨
npm run dev            # 개발 서버 실행
```

브라우저에서 http://localhost:5173 을 열면 돼요. 코드를 고치면 저장하자마자 화면에 바로 반영돼요.

- 서버(Spring)가 꺼져 있어도 화면은 뜹니다. 로그인이 필요한 메뉴(내 플랜 등)를 누르면 로그인 화면으로 가요.
- 배포용 빌드: `npm run build` → `dist/` 폴더가 생김

## 2. `.env` 설정

| 이름 | 값 | 설명 |
|---|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8080/api` | Spring 서버 주소. 끝에 `/api` 까지 |
| `VITE_GOOGLE_CLIENT_ID` | `xxxx.apps.googleusercontent.com` | Google 클라이언트 ID (아래 3번에서 발급) |

`.env` 를 바꾸면 `npm run dev` 를 껐다 켜야 반영돼요. `.env` 는 git 에 올리지 않아요(.gitignore 에 들어 있음).

## 3. Google 클라이언트 ID 발급 (한 번만)

1. https://console.cloud.google.com 접속 → 위쪽에서 **새 프로젝트** 만들기 (예: bangboda)
2. 왼쪽 메뉴 **API 및 서비스 → OAuth 동의 화면**(또는 "Google 인증 플랫폼") → 시작하기
   - 앱 이름: 방보다, 지원 이메일: 내 메일, 대상(User type): **외부**
   - 테스트 중에는 **테스트 사용자**에 팀원 Gmail(동재, 태현)을 추가
3. **클라이언트(사용자 인증 정보) → 클라이언트 만들기 → OAuth 클라이언트 ID**
   - 애플리케이션 유형: **웹 애플리케이션**
   - **승인된 JavaScript 원본**: `http://localhost:5173` 그리고 `http://localhost` (둘 다 추가)
   - 리디렉션 URI는 비워 둬도 돼요 (버튼 방식이라 필요 없음)
4. 만들어진 **클라이언트 ID** 를 `.env` 의 `VITE_GOOGLE_CLIENT_ID=` 뒤에 붙여 넣기
5. **같은 클라이언트 ID 를 Spring(태현님/백엔드)에도 알려 주세요.** 서버가 ID 토큰을 검증할 때 "이 토큰이 우리 앱용(aud)인지" 이 값으로 확인해요.

※ 설정 저장 후 반영까지 몇 분 걸릴 수 있어요. 버튼이 안 뜨거나 "origin not allowed" 오류면 3번의 JavaScript 원본을 다시 확인하세요.

## 4. 폴더 구조

```
src/
├─ main.js                 앱 시작 (Pinia → 라우터 순서로 등록)
├─ App.vue                 공통 틀 (헤더 + 화면 자리)
├─ api/
│  ├─ http.js              ★ axios 공통 설정 (baseURL, 토큰 헤더, 401 → 재발급 → 재시도, 에러 모양 통일)
│  ├─ auth.js              #1 Google 로그인, #1-1 재발급, #1-2 로그아웃
│  └─ members.js           #2 내 정보, #3 닉네임 수정, #4 탈퇴
├─ stores/
│  └─ auth.js              ★ 로그인 상태 (accessToken, member) - Pinia
├─ router/
│  └─ index.js             ★ 주소 목록 + 로그인 가드
├─ components/
│  ├─ AppHeader.vue        상단 메뉴, 로그인/로그아웃 버튼
│  └─ GoogleLoginButton.vue Google 로그인 버튼
└─ views/                  화면 (지금은 빈 껍데기, TODO 에 쓸 API 번호 적어 둠)
```

새 API 를 추가할 때는 `api/` 에 파일을 하나 만들고(예: `api/plans.js`) 아래처럼 `http` 만 쓰면 토큰·재발급은 자동이에요.

```js
import { http } from './http.js'
export async function getPlans() {
  const { data } = await http.get('/plans') // GET {baseURL}/plans
  return data                              // 명세대로 응답은 감싸지 않은 데이터 그대로
}
```

에러가 나면 `err.status`(401, 404…), `err.code`(`PLAN_NOT_FOUND` 등), `err.message`(서버가 준 한국어 문구)를 보면 돼요. 서버가 꺼져 있으면 `err.code === 'NETWORK_ERROR'`.

## 5. 화면 주소 (와이어프레임 기준)

| 주소 | 와이어프레임 | 로그인 필요 |
|---|---|---|
| `/` | home (매물 검색) | X |
| `/login` | login | X (로그인돼 있으면 홈으로) |
| `/houses/:houseId` | listing-detail | X |
| `/nickname` | 첫 로그인 닉네임 입력 | O |
| `/plans` | plans | O |
| `/plans/new` | plan-new | O |
| `/plans/:planId/edit` | plan-new (수정) | O |
| `/plans/:planId` | plan-detail | O |
| `/visits/:visitId` | visit-record | O |
| `/analyses/:analysisId` | ai-review | O |
| `/mypage` | mypage | O |
| 그 외 | 404 | X |

로그인 필요한 화면에 비로그인으로 들어가면 `/login?redirect=원래주소` 로 가고, 로그인 후 원래 화면으로 돌아와요.

## 6. 로그인·토큰 흐름 (쉽게)

1. **로그인**: Google 버튼 → Google 이 **ID 토큰**을 줌 → `POST /api/auth/google { idToken }` → 서버가 **Access 토큰**(30분, 응답 Body)과 **Refresh 토큰**(14일, HttpOnly 쿠키)을 줌
2. **Access 토큰은 Pinia(메모리)에만** 보관. localStorage 에 안 넣어요(명세 규칙). 모든 요청에 `Authorization: Bearer ...` 자동으로 붙음
3. **30분 지나 401** 이 오면 → 자동으로 `POST /api/auth/refresh` (쿠키가 알아서 같이 감) → 새 Access 받아서 **원래 요청 다시 보냄**. 사용자는 모름
   - 여러 요청이 동시에 401 나도 재발급은 **1번만** 해요. Refresh 는 쓸 때마다 바뀌는(회전) 방식이라 두 번 쓰면 서버가 "재사용"으로 보고 강제 로그아웃시키기 때문
4. **새로고침**하면 메모리가 비니까, 앱이 뜰 때 한 번 재발급을 시도해서 로그인 상태를 복구 (`stores/auth.js` 의 `init()`)
5. Refresh 도 만료(14일)면 → 로그인 화면으로
6. **로그아웃**: `POST /api/auth/logout` → 서버가 쿠키 삭제, 프론트는 메모리의 토큰 삭제

## 7. 백엔드(Spring)와 맞춰야 할 것

- **CORS**: 허용 Origin `http://localhost:5173` 명시 + `allowCredentials(true)` (와일드카드 `*` 안 됨). 안 하면 쿠키가 안 가서 재발급이 계속 실패해요
- 로그인 응답의 Refresh 쿠키: `HttpOnly; Secure; SameSite=Strict; Path=/api/auth` (명세 v1.2). `localhost` 는 http 여도 Chrome 에서 Secure 쿠키가 동작해요. 다른 주소(예: IP)로 접속하면 https 가 필요할 수 있어요
- Access 만료 시 401 + `{ "code": "TOKEN_EXPIRED" }`, Refresh 실패 시 401 + `INVALID_REFRESH_TOKEN`
