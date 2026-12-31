# 시스템 구조

Android(Java/XML) → HTTPS REST / MCP Streamable HTTP / WebSocket → NanoKVM-Go → HDMI/USB HID/WOL → PC. LAN 또는 Tailscale 경로 사용. 선택적 Windows 에이전트로 PC 전원/볼륨/모니터링/스크립트 제어.

## 앱 계층
UI(Activity/Fragment/Drawer), ViewModel/상태, Repository, REST/MCP/영상/에이전트 어댑터, 로컬 설정 및 보안 저장소. Retrofit/OkHttp 후보. 네트워크 작업 비동기, 화면 생명주기와 연결 정리. 초기 영상은 기존 웹 UI 활용 가능성 검증.

펌웨어 수정 없음. API 버전별 호환성 및 장비별 기능 탐지. 에이전트 프로토콜은 별도 설계 필요.
