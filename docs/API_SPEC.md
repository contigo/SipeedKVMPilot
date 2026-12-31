# API 연동 초안

참조: https://github.com/sipeed/NanoKVM-Go (server/router/vm.go, server/service/vm/script.go, server/service/ai/mcp.go, docs/mcp-usage.md). 실제 펌웨어 버전별 요청/응답 스키마와 인증을 구현 전 재확인한다.

REST 스크립트: GET /api/vm/script, POST /api/vm/script/upload, POST /api/vm/script/run, DELETE /api/vm/script. 스크립트는 KVM Linux에서 실행된다. WOL은 기존 REST 경로 확인 후 적용. /api/vm/system/reboot는 KVM 자체 재부팅이므로 PC 재부팅으로 사용 금지.

MCP: HTTPS /api/mcp, 전용 Bearer 키, Streamable HTTP. screenshot, type_text, press_keys, move_mouse, click_mouse, scroll_mouse. 좌표 0~1. MCP 활성화 필요. REST 인증과 분리. 영상 및 WebSocket 입력은 기존 프로토콜 검증 후 적용.

PC 에이전트 API는 미확정. 실제 장비에서 호출 검증 전 구현 완료로 간주하지 않는다.
