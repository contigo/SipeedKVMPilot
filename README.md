# Sipeed KVM Pilot

NanoKVM-Go/Go+용 비공식 Android 원격 제어 앱. 공식 펌웨어 수정 없이 Java/XML 기반으로 개발한다.

## 주요 기능
KVM 목록/등록/편집, LAN 및 Tailscale 접속, 전원 관리, 영상 및 원격 입력, 스크립트, 모니터링, 예약 작업.

## 개발 문서
- [PROJECT_PLAN](docs/PROJECT_PLAN.md)
- [FEATURE_SPEC](docs/FEATURE_SPEC.md)
- [UI_DESIGN](docs/UI_DESIGN.md)
- [ARCHITECTURE](docs/ARCHITECTURE.md)
- [API_SPEC](docs/API_SPEC.md)
- [SECURITY](docs/SECURITY.md)
- [ROADMAP](docs/ROADMAP.md)
- [TEST_PLAN](docs/TEST_PLAN.md)

## 현재 상태
v0.1.0 다중 프로필 목록과 등록·편집·삭제, 접속 UI를 구현했다. 연결 테스트와 접속은 미리보기이며 장비에 요청을 보내지 않는다. 실제 인증은 v0.2.0에서 검증한다.

JDK 17과 Android SDK 36 환경에서 `gradlew.bat assembleDebug testDebugUnitTest`로 빌드 및 단위 테스트를 실행한다. Gradle 9.5.0, AGP 9.1.1을 사용한다.

Sipeed 공식 제품이 아니다. 인증정보와 서명키는 공개하지 않는다.
