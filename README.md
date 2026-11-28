# IoT 기반 스마트 주차장 관리 및 출입 제어 시스템 (Java CLI)

소프트웨어시스템분석및설계 텀프로젝트 구현 코드입니다.
클래스 다이어그램 v0.3(클래스 45개)의 패키지·클래스 이름을 그대로 따릅니다.

## 1. 실행 방법

필요: **JDK 17 이상**

| 환경 | 실행 |
|---|---|
| Windows | `run.bat` 더블클릭 → 창 3개가 열립니다 |
| macOS/Linux | `sh run.sh` → 관리자 창이 열리고, 시뮬레이터·로그 실행 명령이 화면에 안내됩니다 |
| IntelliJ | `src`를 Sources Root로 지정 → `parking.app.ParkingSystemApp` 실행 → 관리자·시뮬레이터·로그 창 3개가 새로 열림 (IDE 콘솔은 안내만 출력하고 종료) |

관리자 계정: `admin` / `admin1234`

```
┌──────────────────┐   TCP 5050   ┌──────────────────────────┐
│ ② 시뮬레이터 창   │ ───────────▶ │ ① 관리자 창 (주차장 시스템) │
│ 현장 장치 + 운전자 │ ◀─────────── │ 관리자 메뉴 + 업무 로직     │
└──────────────────┘              └────────────┬─────────────┘
                                               │ logs/system.log
                                  ┌────────────▼─────────────┐
                                  │ ③ 실시간 로그 창 (PowerShell) │
                                  └──────────────────────────┘
```

- 시뮬레이터 창이나 로그 창이 안 뜨거나 닫았을 때: `simulator.bat`, `log.bat` 더블클릭 (run.bat 실행 중이어야 함)
- 창을 자동으로 띄우지 않으려면: `java -cp out parking.app.ParkingSystemApp --no-launch`
- 한글 입력이 깨지는 콘솔이면 차량번호를 `12GA3456`처럼 영문으로 입력해도 됩니다.

## 2. 시뮬레이터 명령

| 명령 | 의미 (액터) | 시스템 반응 |
|---|---|---|
| `enter 12가3456 [신뢰도]` | 입구 카메라 인식 | `[G1 차단기] Open door` / `입차 불가: 만차` 등 |
| `exit 12가3456` | 출구 카메라 인식 | 정산 완료면 Open door, 아니면 정산 안내 |
| `pass` / `pass out` | 입구/출구 차단기 통과 | `Close door` |
| `unreadable` | 번호판 인식 실패 | 재촬영 3회 → 키오스크 입력 안내 |
| `manual 12가3456` | 키오스크 직접 입력 (운전자) | 인식 확정 후 입차 처리 |
| `spaces` | 잔여 공간 조회 (운전자) | 구역별 현황 그리드 |
| `fee 12가3456` / `pay 12가3456 [fail]` | 요금 조회·결제 (운전자) | 결제 후 출구에서 기다리던 차량은 자동 출차 |
| `park A-01` / `leave A-01` | 주차면 센서 | 주차면 점유 상태 갱신 |
| `fail BAR-G1` / `recover BAR-G1` | 장치 고장·복구 | 관리자 알림, 차단기 FAULT |
| `time +2h` / `+30m` / `+45s` | 시간 진행 | 요금, 15분 유예, 30초 통과 대기, 장기 주차 |

## 3. 시연 시나리오 예시

```
enter 12가3456      → Open door           (일반 차량 입차)
pass                → Close door
enter 34나5678      → 정기권 차량 입차     (기본 데이터: 정기권 등록 차량)
pass
enter 99하9999      → 입차 불가: 출입 제한 차량입니다
enter 12가3456      → 관리자 확인 중 (중복 입차 → 관리자 알림)
time +2h
exit 12가3456       → 정산이 필요합니다: 4,000원
pay 12가3456 fail   → 결제 실패 (미정산 유지)
pay 12가3456        → 결제 완료 → Open door (출차 계속)
pass out            → Close door
enter 11가1111 0.5  → 재촬영 1/3, 2/3, 3/3 → 키오스크 입력 안내
manual 11가1111     → Open door
time +45s           → 30초 안에 통과하지 않음 → 입차 취소
```
관리자 창: 6) 알림 확인, 2) 차단기 원격 제어(열림 고정), 8) 이력·통계 보고서 등

## 4. 패키지와 클래스 (클래스 다이어그램 대응)

| 패키지 | 클래스 |
|---|---|
| `vehicle` (1 차량 관리) | Vehicle, AccessPermission, VehicleManagementInteraction, VehicleAccessService |
| `access` (2 출입 제어) | LicensePlateRecognitionRecord, ParkingSession, BarrierControlRecord, BarrierControlInteraction, GateControl, BarrierControl, LicensePlateRecognizer, AccessPolicyEvaluator, Gate |
| `fee` (3 요금 관리) | ParkingSettlement, ParkingFeePolicy, Payment, ParkingFeePolicyInteraction, PaymentInteraction, PaymentProxy, PaymentControl, ParkingFeeCalculator |
| `space` (4 주차 공간) | ParkingLot, ParkingZone, ParkingAvailabilityService, ParkingSpace |
| `iot` (5 IoT 장치) | IotDevice, Camera, Barrier, DisplayBoard, VehicleSensor, ParkingSpaceSensor, RepairRequest, DeviceFault, IotDeviceControl, AdministratorAlertInteraction |
| `operation` (6 운영 관리) | AdminSession, TemporaryClosure, ParkingViolation, OperatingHours, AdminAccount, AuthenticationService |
| `history` (7 이력·통계) | ParkingReport, HistoryService, CorrectionHistory, OccupancyHistory |
| `enumeration` | 문서 9장의 열거형 19개 (DayOfWeek는 `java.time.DayOfWeek` 사용) |

### 클래스 다이어그램에 추가가 필요한 경계 클래스 (4개)
문서의 4·6·7장, 5장 장치 관리에는 화면(user interaction) 클래스가 없어서 구현하면서 추가했습니다.

| 클래스 | 패키지 | 담당 화면 |
|---|---|---|
| ParkingSpaceInteraction | space | 주차 현황 조회, 구역·주차면·전용 구역 관리 |
| IotDeviceInteraction | iot | 장치 등록·관리, 수리 요청 |
| ParkingOperationInteraction | operation | 관리자 로그인, 운영 시간·휴장, 위반 등록, 장기 주차 조회 |
| HistoryInteraction | history | 이력 조회, 기록 정정, 통계 보고서 |

### 구현 보조 클래스 (분석 다이어그램에는 넣지 않음)
| 클래스 | 역할 |
|---|---|
| `iot.DeviceGateway`, `iot.DeviceMessage` | 시뮬레이터와의 소켓 통신 (MQTT로 바꿀 때 여기만 수정) |
| `infra.DataStore`, `infra.AdminAlert` | 메모리 저장소, 관리자 알림 |
| `common.Core` | 업무 처리 스레드 1개 (시뮬레이터 이벤트와 관리자 메뉴의 동시 접근 방지) |
| `common.SimClock` | 시뮬레이션 시계 |
| `common.EventLog`, `ConsoleIO`, `ConsoleInteraction`, `BusinessException`, `IdGenerator` | 로그, 콘솔 입출력, 화면 공통 부모, 대안 흐름 예외, ID 생성 |
| `app.*`, `simulator.SimulatorApp` | 실행 진입점, 객체 연결, 관리자 메인 메뉴, 시뮬레이터 |

## 5. 통신 메시지 (한 줄 텍스트, UTF-8)

| 방향 | 형식 |
|---|---|
| 장치 → 시스템 | `CAMERA G1 READ 12가3456 0.95`, `CAMERA G1 NOIMAGE`, `VSENSOR G1 PASSED`, `BARRIER G1 ACK OPEN`, `BARRIER G1 ERROR 내용`, `SPACE A-01 OCCUPIED`, `KIOSK G2 PAY 12가3456 card`, `DEVICE BAR-G1 FAULT`, `TIME SIM ADVANCE 7200` |
| 시스템 → 장치 | `BARRIER G1 OPEN`, `BARRIER G1 CLOSE`, `DISPLAY G1 SHOW 문구`, `KIOSK G2 SHOW 문구`, `CAMERA G1 RECAPTURE` |

## 6. 단순화한 부분 (보고서 개선 계획 후보)
- 번호판 영상 인식 대신 시뮬레이터가 보낸 문자열과 신뢰도로 인식 결과를 검증
- 외부 결제는 가상 결제(`PaymentProxy`)
- 데이터는 메모리에만 저장 (종료하면 사라짐)
- 장치 통신은 TCP 소켓 (실제 장치 연동 시 MQTT로 교체 가능한 구조)
