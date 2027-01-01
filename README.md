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
v0.3.0에서는 목록에서 기기를 선택해 인증하면 홈, 원격제어, 스크립트, 설정 탭이 열린다. 메뉴 버튼 또는 화면 왼쪽 가장자리 가운데에서 오른쪽으로 밀어 기기를 선택하거나 재연결 및 로그아웃할 수 있다. 뒤로 가기는 메뉴 닫기 → 홈 → 목록 순서이며 앱 중지 시 로컬 세션을 정리한다. 전원, 영상, 입력, 스크립트, 모니터링, 예약은 후속 버전에서 제공할 예정이다. HTTP 프로필은 저장만 가능하다.

JDK 17과 Android SDK 36 환경에서 `gradlew.bat assembleDebug testDebugUnitTest`로 빌드 및 단위 테스트를 실행한다. Gradle 9.5.0, AGP 9.1.1을 사용한다.

Sipeed 공식 제품이 아니다. 인증정보와 서명키는 공개하지 않는다.

### 자체 서명 HTTPS 및 로그아웃
기기 자체 또는 별도로 인증한 관리자 콘솔에서 서버 리프 인증서의 SHA-256 지문을 확인하고 프로필에 입력한다. 접속 중 네트워크에 표시된 지문을 복사하지 않는다. 공인 인증서는 지문을 비워 기본 인증서 검증을 사용한다. 고정한 인증서가 변경되면 로그인을 중단하고 독립적으로 재확인한 새 지문으로 편집한다. 주소 변경은 새 프로필 사용을 권장한다.

로그아웃 버튼은 로컬 세션을 삭제하고 서버 로그아웃을 요청한다. 기기 설정에 따라 다른 세션도 만료될 수 있다. 뒤로 가기, 앱 중지 및 연결 테스트 종료는 로컬 세션만 정리한다.
