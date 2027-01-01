# 테스트 계획

- UI: Drawer 열기/닫기, 뒤로가기, 4개 탭, 홈 제외 항목, 모니터링 높이, 가로/세로 및 폴더블 레이아웃.
- 연결: 정상/오류 인증, TLS, 오프라인, 재연결, 타임아웃, 기기 변경.
- 전원: WOL, 절전, 종료, 재부팅 각각 실제 대상 상태 확인. KVM 자체 재부팅과 혼동 금지.
- 영상/입력: 스트림 재연결, 좌표, 키 해제, 캡처, 음소거.
- 스크립트: CRUD, 실행 실패, 로그, 대상 구분, 위험 확인.
- 모니터링/예약: 미지원 값, 폴링 중단, 시간대, 재시도, 백그라운드 제한.
- 보안: 비밀정보 커밋 여부, 인증서 검증, 로그 마스킹.

버전별 빌드 및 회귀 테스트 기록. 실제 장비 테스트와 모의 테스트 구분. 실패/미검증 항목 기록. 버전별 결과는 아래에 기록한다.

## 최초 실행 및 인증 테스트
저장 정보 없음, 입력 검증, 연결 테스트, 정상/실패 인증, 저장 선택, 자동 연결 on/off, 인증서 오류/변경, 세션 만료, 네트워크 끊김/복구, PC 전원 꺼진 상태의 KVM 접속, 인증 전 메인 진입 차단. v0.1.0 UI 모의 테스트와 v0.2.0 실제 장비 테스트 구분.

## KVM 목록 및 포트 테스트
빈 목록, 다중 등록/수정/삭제, 재실행 후 목록 유지, 선택 프로필 인증, 다른 프로필 세션 혼용 방지, 기본 443/80 및 사용자 포트(1~65535), LAN/Tailscale/MagicDNS, 인증서 오류, 상태 미확인 표시, 자동 로그인 시 목록 유지. 실제 연결은 v0.2.0에서 검증.

## 편집 추가 테스트
연필 클릭 시 접속하지 않고 편집 진입, 기존 값 표시(비밀번호 제외), 저장/취소, 포트 검증, 비밀번호 미입력 유지, 주소/인증 변경 후 세션 무효화, 재실행 후 변경 유지, 삭제 확인.

편집 아이콘 35dp, 터치 영역 최소 48dp 적용 및 검증.

## v0.1.0 체크포인트 (2027-01-01)

- Microsoft JDK 17, Gradle 9.5.0, AGP 9.1.1, SDK 36. assembleDebug 및 apksigner verify 통과. testDebugUnitTest 2건 통과(주소 및 포트).
- MINI_API_36 런처에서 빈 목록, 예시 IPv4·Tailscale 대역·MagicDNS 형식 다중 등록, HTTPS 443·HTTP 80·지정 8443, 접속과 연결 테스트 미리보기, 연필 편집, 65536 거부, 취소, 9443 저장 및 재시작, 확인 후 삭제 통과. 화면 트리 수집 실패 후 기존 목록에서 재개했다.
- APK 벡터 35dp, 420dpi 화면에서 편집 버튼 137×137px(약 52dp).
- 디버그 APK SHA-256 `829505816B84C9A08EFC6BBF143DEA1D0F77CCC8A7905E6E79B725160BF53C6D`.
- 실물 장비 및 네트워크 통신 미검증. 인증정보 유지와 세션 분리의 실제 로그인 검증은 v0.2.0에서 수행한다. 릴리스 빌드 미실시.

## v0.2.0 체크포인트 (2027-01-01, 진행 보류)

- 기준 커밋 7d68e0b. 원격 HEAD 일치, 기존 v0.1.0 APK 해시 일치. 프로젝트 Microsoft JDK 17 및 MINI_API_36 확인.
- NanoKVM-Go [공식 로그인 처리](https://github.com/sipeed/NanoKVM-Go/blob/15cea067281202b928eab1747dccff683808f692/server/service/auth/login.go)와 [클라이언트](https://github.com/sipeed/NanoKVM-Go/blob/15cea067281202b928eab1747dccff683808f692/web/src/api/auth.ts) 확인. POST /api/auth/login에 username/password 전송. requires2FA 응답은 인증 완료가 아니며 challenge/code로 후속 요청. 성공 시 data.token과 nano-kvm-token 쿠키 발급. 인증 비활성 응답은 인증 성공과 구분. POST /api/auth/logout은 서버 설정에 따라 다른 세션에도 영향 가능.
- 승인된 실물 KVM 및 접근 경로 미확보. 재개 시 대상 펌웨어의 만료·갱신 정책과 호환성 확인 후 구현, 모의 서버 및 에뮬레이터 테스트, 승인된 실물 인증 검증 필요. v0.2.0 구현·빌드·테스트·커밋·푸시 미실시.

## v0.2.0 로컬 모의 검증 (2027-01-01)

- MINI에서 gradlew.bat --offline testDebugUnitTest 통과. EndpointTest 2건, LoginTest 6건. 임시 인증서와 루프백 TLS 서버 사용.
- 계정별 토큰 구분, 자동 로그인 동의 조건, 2단계 인증, 인증 실패·잘못된 응답·리디렉션·과대 응답·신뢰하지 않는 인증서·HTTP 거부 확인. 연결 중단 후 1회 재시도 및 재시도 제한 검증.
- 프로필 선택 시에만 자동 로그인. 연결 테스트는 인증 후 세션을 보관하지 않음. 주소·포트·프로토콜·계정 변경 시 기존 비밀번호를 재사용하지 않음. 로그아웃은 앱 내부 세션만 정리.
- 미검증: 에뮬레이터 UI, 실물 및 펌웨어 응답 형식, 세션 만료·갱신. 자체 서명 인증서 등록 미지원. APK 배포 및 릴리스 미실시.

## v0.2.0 추가 검증
- 로컬 testDebugUnitTest 12건 통과 (EndpointTest 2, LoginTest 10). 프로필·주소·포트 격리, 지문 누락·오류·일치, 인증서 교체·만료, 서버 로그아웃과 401 및 재접속 확인.
- assembleDebug 및 apksigner 검증 후 MINI_API_36 설치. 등록 화면에서 자체 서명 임시 TLS 서버(호스트명 불일치)에 지문으로 연결 테스트 및 모의 OTP 성공. 프로필 저장 없이 종료.
- 실물 로그인·로그아웃·재접속 및 실제 만료 동작은 미검증.

## 2027-01-02 MINI v0.2.0 재검증
- main 7d68e0b 및 진행 중 변경 기준. 오프라인 전체 재실행으로 debug 조립 및 단위 테스트 12건 통과. apksigner 검증 및 MINI_API_36 덮어쓰기 설치 성공. 보관한 debug APK SHA-256 B1C858BD5C937916191A2189931BF782ABC0B9D0507BA7ED33A24B2AD0AD2C5D.
- MAIN/LAUNCHER로 MainActivity 콜드 시작 → 목록 → 신규 등록 → 임시 루프백 TLS 서버와 지문 기반 연결 테스트 → 모의 2단계 인증 → 인증 성공 표시 → 저장 취소 및 목록 복귀 확인.
- 이번 UI 검증에서 저장 프로필 선택 및 자동 로그인, 로그아웃, 재연결은 미확인. 승인된 실물 경로가 없어 펌웨어 인증 및 만료·갱신 미검증. ROADMAP의 실물 검증 전 단계로 유지. 릴리스 빌드 및 배포 미실시.

## v0.2.0 final verification - 2027-01-02 (MINI)

- Supersedes the earlier pending physical-device verification entries. Directly tested the exact rebuilt debug APK (SHA-256 B1C858BD5C937916191A2189931BF782ABC0B9D0507BA7ED33A24B2AD0AD2C5D) installed on API 36 emulator, using the user's authorized NanoKVM Go+ saved profile. Actual HTTPS login PASS, actual logout success PASS, actual reconnect PASS. Repeated physical checks on both the preceding and rebuilt APK. The device certificate fingerprint was independently verified and matched; no credentials, certificate identifiers or private addresses are recorded here.
- Latest unit test results: EndpointTest 2/2, LoginTest 10/10, no failures/errors. Mock TLS, certificate pinning and two-factor flow tested; real OTP was not required by the actual device session.
- Verified SHA-256 of installed base APK matches the rebuilt artifact. Verified existing profile preserved after in-place installation. v0.1.0 original artifact and current artifact both verified by apksigner and the signer matches; application ID unchanged and versionCode increased 1 to 2. Real Fold6 hardware test was not performed. Debug APK for development prerelease only.

## v0.3.0 — MINI, 2027-01-02

- JDK 17, fresh debug unit tests 14/14 (Endpoint 2, Login 10, Section 2). Debug APK verified by apksigner with the v0.2.0 signer, unchanged application ID and versionCode 3. Installed in place on API 36. Installed SHA-256 matches 7B6611DBAB8C7663E4742EEB144420F8BDE521A01CD028357C0DD38EC7881D53.
- Launcher → preserved profile → actual NanoKVM Go+ authentication → Home. Verified reconnect, logout, login again, device selection, registration cancel and background session cleanup. No profile writes or physical control requests.
- Checked four tabs, Home exclusions, 105 px (40 dp) metrics, unavailable values, disabled power buttons, menu button, left edge, reverse swipe, outside tap and Back. Fixed system gesture conflict and stale drawer Back handling after leaving via drawer. Back closes the drawer first, then returns to Home, then to profiles.
- Portrait, landscape (scroll to scheduled tasks), and simulated unfolded 1800×2150 viewport. Original display settings restored. Physical hinge, Fold6 and pre-33 hardware unverified. Future controls are placeholders only.
