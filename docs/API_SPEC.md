# API 연동 초안

참조: https://github.com/sipeed/NanoKVM-Go (server/router/vm.go, server/service/vm/script.go, server/service/ai/mcp.go, docs/mcp-usage.md). 실제 펌웨어 버전별 요청/응답 스키마와 인증을 구현 전 재확인한다.

REST 스크립트: GET /api/vm/script, POST /api/vm/script/upload, POST /api/vm/script/run, DELETE /api/vm/script. 스크립트는 KVM Linux에서 실행된다. WOL은 기존 REST 경로 확인 후 적용. /api/vm/system/reboot는 KVM 자체 재부팅이므로 PC 재부팅으로 사용 금지.

MCP: HTTPS /api/mcp, 전용 Bearer 키, Streamable HTTP. screenshot, type_text, press_keys, move_mouse, click_mouse, scroll_mouse. 좌표 0~1. MCP 활성화 필요. REST 인증과 분리. 영상 및 WebSocket 입력은 기존 프로토콜 검증 후 적용.

PC 에이전트 API는 미확정. 실제 장비에서 호출 검증 전 구현 완료로 간주하지 않는다.

## 접속 및 인증 우선 검증
v0.2.0 구현 전에 공식 소스에서 로그인 요청/응답, 세션 쿠키 또는 토큰, 만료/갱신, 로그아웃, 2차 인증 지원 여부를 확인한다. 실제 스키마는 아직 확정하지 않는다. 연결 테스트는 HTTPS 접근과 인증 성공을 분리한다. MCP 키는 최초 로그인에 요구하지 않는다.

## 연결 주소
LAN IP/Tailscale IP/MagicDNS를 호스트로 사용하고 서비스 포트를 적용한다. HTTPS 기본 443, HTTP 기본 80, 명시적 포트 우선. Tailscale 연결 자체가 HTTPS 인증서를 제공하는 것은 아니므로 인증서 검증 유지. 공식 참고: https://tailscale.com/docs/how-to/connect-to-devices

## v0.2.0 인증 구현
[공식 라우터](https://github.com/sipeed/NanoKVM-Go/blob/main/server/router/auth.go)와 [JWT 미들웨어](https://github.com/sipeed/NanoKVM-Go/blob/main/server/middleware/jwt.go)에 따라 POST /api/auth/logout 요청에 Bearer 토큰을 사용한다. HTTP 401은 만료 또는 무효로 처리한다. [로그아웃 구현](https://github.com/sipeed/NanoKVM-Go/blob/main/server/service/auth/login.go)은 RevokeTokensOnLogout 설정에 따라 전체 세션을 무효화할 수 있다.
