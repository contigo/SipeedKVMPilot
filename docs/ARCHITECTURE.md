# 시스템 구조

Android(Java/XML) → HTTPS REST / MCP Streamable HTTP / WebSocket → NanoKVM-Go → HDMI/USB HID/WOL → PC. LAN 또는 Tailscale 경로 사용. 선택적 Windows 에이전트로 PC 전원/볼륨/모니터링/스크립트 제어.

## 앱 계층
UI(Activity/Fragment/Drawer), ViewModel/상태, Repository, REST/MCP/영상/에이전트 어댑터, 로컬 설정 및 보안 저장소. Retrofit/OkHttp 후보. 네트워크 작업 비동기, 화면 생명주기와 연결 정리. 초기 영상은 기존 웹 UI 활용 가능성 검증.

펌웨어 수정 없음. API 버전별 호환성 및 장비별 기능 탐지. 에이전트 프로토콜은 별도 설계 필요.

## 시작 및 세션 흐름
Launcher → 저장 프로필 확인 → 접속 화면 또는 자동 연결 → 인증 성공 → MainActivity. 인증 실패 시 접속 화면으로 복귀. 세션 관리자는 REST 인증과 MCP 키를 분리하고 KVM 연결과 PC 상태를 독립 관리한다. 저장 정보는 Keystore 기반 암호화. 자동 연결은 사용자 선택 시에만 수행.

## 시작 흐름 개정
Launcher → KVM 프로필 목록 → 선택 또는 신규 등록 → 선택 프로필 인증 → MainActivity. 프로필별 고유 ID, 주소, 프로토콜, 포트, 인증정보 참조, 세션을 분리. 앱 시작 시 목록 생략 금지. 삭제 시 해당 인증정보와 세션 정리.
