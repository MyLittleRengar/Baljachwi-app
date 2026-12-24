<div align="center">

<img src="docs/icon.svg" width="96" alt="발자취 로고" />

# 발자취

**내 이동 경로 기록**

이동 경로를 백그라운드로 기록하고, 하루를 한 줄로 회고하는 안드로이드 앱

![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.1%2B-3DDC84?logo=android&logoColor=white)
![Room](https://img.shields.io/badge/Room-2.8-3DDC84?logo=android&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase-3FCF8E?logo=supabase&logoColor=white)
![Kakao Map](https://img.shields.io/badge/Kakao_Map-FFCD00?logo=kakao&logoColor=black)

</div>

---

## 소개

발자취는 포그라운드 서비스로 이동 경로를 기록하고, 카카오 지도 위에 경로 선과 장소 마커로 보여 주는 개인용 안드로이드 앱입니다.
기록은 폰 안의 Room DB에 먼저 저장되어 인터넷이 없어도 동작하고, 연결되면 Supabase와 동기화됩니다.
[baljachwi-web](https://github.com/MyLittleRengar/baljachwi-web)과 같은 Supabase 프로젝트를 사용하므로, 앱에서 기록한 내용을 웹에서도 보고 편집·공유할 수 있습니다.
하루 회고와 주간 회고를 쓰고, 그날의 발자취·지출·날씨와 함께 돌아볼 수 있습니다. 지출은 가계부 [chagok-app](https://github.com/MyLittleRengar/chagok-app)이 쓰는 Supabase 프로젝트에 따로 로그인해 읽어 옵니다.

## 주요 기능

| 탭 | 기능 |
| --- | --- |
| 🏠 **홈** | 이번 주 거리와 주간 목표 달성률, 최근 기록 8개, 최근 16주 활동 달력, 최근 30일 유형별 비중, 누적 거리·횟수·이동 시간, 가장 멀리 간 기록·가장 오래 걸린 기록 |
| 📍 **기록** | 가장 최근 기록의 경로·마커 지도, 내 위치 표시, 활동 유형 선택 후 기록 시작·일시정지·재개·종료, 기록 중 점 개수와 마지막 위치 기록 시각, 배터리 최적화 안내 카드 |
| 🗂️ **목록** | 기록 이름 검색, 목록·달력 보기, 정렬(최신순·오래된순·거리순·시간순), 활동 유형·기간(최근 7일 / 이번 달 / 올해) 필터, 개수·총 거리 합계, GPX·KML·CSV 가져오기, 웹 백업(JSON) 복원 |
| 📊 **요약** | 월간·연간 기록 횟수, 총 거리·시간·이동 시간, 평균 속도, 회당 거리, 일별·월별 거리 막대 그래프, 활동 유형별 표, 가장 멀리 간 기록·가장 오래 걸린 기록 |
| 📝 **회고** | 하루 한 줄 회고·기분·감정, 이 날의 발자취·지출·날씨, 주간 회고, 지난 오늘, 기분 히트맵, 회고록 리포트, 패턴 인사이트 |
| ⚙️ **설정** | 기본 활동 유형, 기록 간격, 위치 정확도 기준, 거리 단위(km / mi), 주간 목표(10 / 20 / 30 / 50 / 100km), 실시간 업로드, 저녁 회고 알림, 회고 백업, 앱 잠금, 빠른 실행(타일·위젯) 안내, 자동 기록·장소 알림, 저장 공간·백업, 휴지통, 계정·동기화·로그아웃 |

### 기록 상세

- 경로 지도와 거리·시간·이동 시간·평균 속도 요약
- 이름 변경, 활동 유형 변경, 공유 링크 관리
- 공유 링크: 만료(무제한 / 1일 / 7일 / 30일), 프라이버시 구역(시작·끝 주변 100m~1km 숨김), 조회수·마지막 조회 시각, 새 링크로 교체(이전 링크 무효), 만든 링크에서 '기록이 끝나면 공유 중지' 설정, 공유 중지
- 이 날의 회고 보기, 회고 탭으로 이동
- 내보내기: GPX(운동·지도 앱), KML(구글 어스), CSV(엑셀·구글 시트) 파일로 원하는 위치에 저장
- 기록 편집, 다른 기록과 합치기, 휴지통으로 이동 (기록 중인 기록은 불가)
- `마커 찍기` 버튼 후 지도 탭, 또는 지도를 길게 눌러 마커 추가
- 마커를 눌러 제목·메모 수정, 삭제

### 회고

| 기능 | 내용 |
| --- | --- |
| 하루 회고 | 한 줄 회고(200자), 기분 5단계, 감정 최대 3개, 날짜마다 바뀌는 오늘의 질문, 연속 기록 일수. 인터넷이 없어도 기기에 저장되고, 연결되면 앱이 꺼져 있어도 서버에 올림 |
| 이 날의 기록 | 그날의 발자취, 가계부 지출·수입, 날씨 |
| 주간 회고 | 일요일~토요일 한 주를 돌아보는 글, 주마다 바뀌는 질문, 기록 일수·평균 기분·가장 많이 느낀 감정 (인터넷 필요) |
| 지난 오늘 | 1개월 전과 1~5년 전 같은 날의 회고·발자취 |
| 기분 히트맵 | 1년 동안의 기분을 날짜별 색으로 표시 |
| 회고록 리포트 | 월간·연간 평균 기분, 이동 거리, 지출·수입, 많이 느낀 감정, 가장 좋았던·힘들었던 하루, 주간 회고(연간은 최근 8주)를 모아 이미지로 공유 |
| 패턴 인사이트 | 최근 30일 / 90일 / 1년의 요일·움직임·지출·날씨·감정별 평균 기분과 자주 나온 말 |
| 저녁 회고 알림 | 정한 시각(기본 오후 9시)에 알림, 일요일에는 주간 회고도 안내, 누르면 회고 탭 열기 |
| 회고 백업 | 마크다운·CSV·JSON으로 내보내기, 앱이나 웹에서 만든 JSON 백업 가져오기(같은 날짜·주는 덮어씀). 주간 회고는 마크다운·JSON에만 포함되고 인터넷 필요 |

- 가계부 연결은 선택 사항입니다. 차곡 계정(2단계 인증을 켰다면 6자리 코드 포함)으로 로그인하면 지출이 표시되고, 발자취에서 로그아웃하면 가계부 연결도 해제됩니다.
- 날씨는 Open-Meteo에서 가져오며, 발자취의 출발 지점을 뭉뚱그린 대략적인 좌표와 날짜만 보냅니다.

### 자동 기록·장소 알림

| 기능 | 내용 |
| --- | --- |
| 자동 기록 | 걷기·달리기·자전거·자동차 중 고른 움직임을 감지하면 기록 시작(1~3분 걸릴 수 있음), 5 / 10 / 20분 동안 움직임이 없으면 종료 |
| 오탐 정리 | 자동으로 시작된 기록이 100m 미만이거나 점이 8개 미만이면 자동으로 삭제 |
| 재시작 방지 | 기록이 끝난 뒤 10분 동안은 자동으로 다시 시작하지 않음 |
| 장소 알림 | 지도나 현재 위치로 장소를 지정하고 반경(100~500m)을 골라 도착·출발 알림, 출발하면 기록 시작, 도착하면 기록 종료 |

- 두 기능 모두 기본은 꺼짐이며, 위치 '항상 허용' 권한이 필요합니다. 자동 기록에는 신체 활동 권한도 필요합니다.
- 재부팅하거나 앱을 업데이트한 뒤에도 자동 기록과 장소 감시를 다시 등록합니다.
- 장소 목록과 자동 기록 설정은 이 기기에만 저장됩니다.

### 실시간 공유

- 설정에서 실시간 업로드를 켜면 기록 중 10초마다 새 위치를 서버에 올립니다 (기본 꺼짐).
- 웹과 공유 링크에서 기록 중인 현재 위치를 볼 수 있습니다. 프라이버시 구역을 설정하면 현재 위치도 그만큼 뒤처져 보입니다.

### 기록 편집·합치기

| 기능 | 내용 |
| --- | --- |
| 앞뒤 자르기 | 슬라이더로 고른 구간만 남김 |
| 구간 삭제 | 고른 구간을 지우고, 앞뒤는 선으로 잇지 않도록 구간을 나눔 |
| 튄 점 자동 정리 | 초속 70m보다 빠르게 튄 점, 80m 넘게 튀었다가 제자리로 돌아온 점을 찾아 지도에 빨간 점으로 미리 보여 준 뒤 지움 |
| 다른 기록과 합치기 | 고른 기록의 경로와 마커를 이 기록에 복사해 별도 구간으로 붙이고, 고른 기록은 휴지통으로 이동 |

- 편집 결과는 남는 점·지워지는 점 개수를 확인한 뒤 적용하며, 서버의 점도 지우고 다시 올립니다.
- 시작·종료 시각은 남은 점 기준으로 다시 맞춥니다.

### 가져오기

- GPX(트랙·웨이포인트), KML(구글 어스의 `gx:Track` 포함), CSV(`latitude`/`lat`, `longitude`/`lon`/`lng` 열 필요) 파일을 새 기록으로 가져옵니다.
- 시간이 없는 점은 5초 간격으로 채우고, 파일의 활동 유형 이름(run, bike, walk, car 등)을 앱의 활동 유형으로 맞춥니다.
- 발자취 웹의 '전체 내보내기' JSON 파일을 고르면 백업으로 인식해 기록을 복원합니다. 이미 있는 기록은 건너뜁니다.

### 저장 공간·백업

설정 → 저장 공간 · 백업 화면에서 관리합니다.

| 기능 | 내용 |
| --- | --- |
| 사용 현황 | 기록 개수, 점 개수, 기기 데이터베이스 크기 |
| 점 줄이기 | 30일 / 90일 / 180일 / 1년 이전 기록의 점을 허용 오차 5 / 10 / 20m로 단순화. 점이 10% 넘게 줄어드는 기록만 대상이며, 미리 계산으로 감소량을 확인한 뒤 실행. 되돌릴 수 없고 서버에도 반영되며 거리가 1% 안팎으로 달라질 수 있음 |
| ZIP으로 저장 | 기록마다 GPX 파일 하나씩 묶은 ZIP 파일로 내보내기. ZIP을 바로 가져올 수는 없고, 압축을 풀어 GPX 파일을 하나씩 가져와야 함 |
| 자동 백업 | 고른 폴더에 7일마다 ZIP 백업, 최근 4개만 보관. 지금 백업, 폴더 바꾸기, 끄기 |

### 빠른 실행

- 빠른 설정 타일 '발자취 기록': 알림창에서 기록 시작·종료, 기록 중 / 일시정지 중 상태 표시
- 홈 화면 위젯(Glance): 대기 중이면 기록 시작과 지난 기록 거리, 기록 중이면 시작 시각·활동 유형과 일시정지·재개·종료 버튼

### 휴지통

- 휴지통의 기록은 남은 일수와 함께 표시되고, 복원·영구 삭제·비우기를 할 수 있습니다.
- 30일이 지난 기록은 동기화할 때 영구 삭제됩니다.
- 휴지통 상태는 웹과 동기화됩니다 (웹에서 휴지통으로 보낸 기록은 앱 목록에서도 빠짐).

### 위치 기록

| 활동 유형 | 기록 간격 | 최소 이동 거리 |
| --- | --- | --- |
| 걷기 | 5초 | 10m |
| 달리기 | 3초 | 10m |
| 자전거 | 5초 | 20m |
| 자동차 | 10초 | 50m |
| 기타 | 5초 | 10m |

- 설정의 기록 간격(촘촘하게 0.5배 / 보통 1배 / 절약 2배)이 위 값에 곱해집니다.
- 위치 정확도 기준보다 오차가 큰 점은 저장하지 않습니다 (기본 50m).
- 일시정지·재개, 앱 재시작 때마다 구간 번호(`segment`)가 바뀌어 끊긴 구간은 선으로 잇지 않습니다.
- 알림에서 바로 일시정지·재개·기록 종료할 수 있고, 위치 신호를 잃으면 알림 문구가 바뀝니다.
- 앱이 종료돼도 시스템이 서비스를 다시 살리면 이어서 기록하고, 다시 띄우지 못하면 "기록이 중단됐어요" 알림을 보냅니다.
- 마지막 점이 6시간보다 오래된 진행 중 기록은 이어붙이지 않고 마지막 점 시각에 종료합니다.

### 그 밖의 특징

- Google 로그인(Credential Manager) + 이메일·비밀번호 로그인 (Supabase Auth)
- 오프라인 우선 동기화: 기록 중 5분마다, 그리고 15분 주기로 WorkManager가 동기화
- 오프라인에서 지운 기록·마커는 대기열에 두었다가 온라인이 되면 서버에서도 삭제
- 웹에서 바꾼 이름·활동 유형·마커와 웹에서 지운 기록을 기기에 반영 (아직 올리지 않은 기기 변경은 덮어쓰지 않음)
- 로그아웃 전 이동 기록과 하루 회고를 동기화하고, 올리지 못한 항목이 있으면 개수를 알리고 확인, 기록 중에는 로그아웃 불가
- 로그아웃하면 이 기기에 저장된 이동 기록과 하루 회고가 지워짐
- 웹의 '내 데이터 전체 삭제'는 서버의 이동 기록과 하루·주간 회고를 삭제. 앱 기기에는 기록과 회고가 남을 수 있으며, 앱에서 로그아웃하면 기기에서도 지워짐
- 공유 링크를 만들 때 집·직장 위치 노출 주의 안내와 프라이버시 구역 설정
- 끝난 기록의 거리·이동 시간은 기기에서 한 번 계산해 저장하고, 목록·요약에서 재사용
- 시스템 설정에 따른 라이트·다크 테마, Pretendard 글꼴
- 앱 잠금: 지문·얼굴 또는 기기 PIN·패턴으로 확인, 잠그는 시점(나갈 때마다 / 1분 뒤 / 5분 뒤) 선택. 켜면 최근 앱 화면 가림과 스크린샷 차단, 잠겨 있어도 기록은 계속됨
- 오프라인이면 지도 대신 경로 모양만 그려서 보여줌

## 기술 스택

| 구분 | 사용 기술 |
| --- | --- |
| 언어 | Kotlin 2.5.0 |
| UI | Jetpack Compose (BOM 2026.12.00), Material 3 |
| 지도 | Kakao Maps SDK for Android 2.15.2 |
| 위치 | Play Services Location 21.4.0 (Fused Location, 활동 전환 감지, 지오펜스) |
| 날씨 | Open-Meteo API |
| 로컬 DB | Room 2.8.5 (KSP) |
| 백그라운드 작업 | 포그라운드 서비스, WorkManager 2.10.0 |
| 위젯 | Jetpack Glance 1.1.1 (App Widget), 빠른 설정 타일 |
| 앱 잠금 | AndroidX Biometric 1.1.0 |
| 백업 폴더 | AndroidX DocumentFile 1.0.1 (저장소 접근 프레임워크) |
| 백엔드 / 인증 | Supabase (supabase-kt 3.9.0: Postgrest, Auth), 가계부 연동용 차곡 Supabase 별도 연결, Ktor OkHttp 3.4.3 |
| Google 로그인 | Credential Manager 1.5.0, Google ID 1.1.1 |
| 직렬화 | kotlinx.serialization |
| 빌드 | Android Gradle Plugin 9.5.3, Gradle 9.6.0 |
| SDK | minSdk 27, targetSdk 37, compileSdk 37 |

## 프로젝트 구조

```
Baljachwi-app/
├── app/
│   ├── schemas/                          # Room 스키마
│   └── src/main/
│       ├── java/com/project/baljachwi/
│       │   ├── BaljachwiApp.kt           # 설정 로드, 카카오 SDK 초기화, 동기화·회고 알림 예약, 자동 기록 등록
│       │   ├── MainActivity.kt           # 진입점, 알림에서 열 탭 처리
│       │   ├── data/
│       │   │   ├── Trip.kt               # 기록(트립) 엔티티
│       │   │   ├── TrackPoint.kt         # 위치 점 엔티티
│       │   │   ├── PlaceMarker.kt        # 장소 마커 엔티티
│       │   │   ├── PendingDeletion.kt    # 서버 삭제 대기열
│       │   │   ├── Daos.kt               # DAO
│       │   │   ├── BaljachwiDatabase.kt  # Room DB, 마이그레이션
│       │   │   ├── ActivityType.kt       # 활동 유형, 기록 간격 배율
│       │   │   ├── AppSettings.kt        # 기기 설정
│       │   │   ├── TripActions.kt        # 마커·기록 수정·삭제 후 동기화 요청
│       │   │   ├── TripStats.kt          # 거리·시간·속도 계산
│       │   │   ├── StatsBackfill.kt      # 끝난 기록의 통계 계산·저장
│       │   │   ├── Summary.kt            # 월간·연간 요약 계산
│       │   │   ├── Geo.kt                # 두 지점 사이 거리
│       │   │   ├── TrackCleaner.kt       # 튄 점 찾기
│       │   │   ├── TripEditor.kt         # 자르기·구간 삭제·합치기
│       │   │   ├── TripExporter.kt       # GPX·KML·CSV 만들기
│       │   │   ├── TripImporter.kt       # GPX·KML·CSV 읽기, 웹 백업 JSON 복원
│       │   │   ├── AppLock.kt            # 앱 잠금 설정·생체 인증
│       │   │   ├── BackupManager.kt      # ZIP 백업, 백업 폴더 관리
│       │   │   ├── BackupWorker.kt       # 7일마다 자동 백업
│       │   │   ├── Simplifier.kt         # 경로 점 단순화
│       │   │   ├── StorageCleaner.kt     # 오래된 기록 점 줄이기
│       │   │   ├── HomeStats.kt          # 홈 탭 계산
│       │   │   ├── LocalReflection.kt    # 기기에 저장하는 하루 회고, DAO
│       │   │   ├── ReflectReminder.kt    # 저녁 회고 알림
│       │   │   ├── ReflectSyncWorker.kt  # 못 올린 회고를 연결되면 업로드
│       │   │   └── remote/
│       │   │       ├── Supabase.kt       # Supabase 클라이언트
│       │   │       ├── Dtos.kt           # 서버 DTO 변환
│       │   │       ├── SyncManager.kt    # 동기화 (올리기·받아오기·삭제 반영)
│       │   │       ├── SyncWorker.kt     # 동기화 작업 예약
│       │   │       ├── LiveUploader.kt   # 기록 중 실시간 업로드
│       │   │       ├── ReflectionRepo.kt # 하루 회고 저장·동기화
│       │   │       ├── WeeklyRepo.kt     # 주간 회고
│       │   │       ├── ReflectBackup.kt  # 회고 내보내기·가져오기 형식
│       │   │       ├── WeatherRepo.kt    # Open-Meteo 날씨
│       │   │       ├── ChagokClient.kt   # 차곡 가계부 연결
│       │   │       ├── ShareApi.kt       # 공유 링크
│       │   │       └── GoogleSignIn.kt   # Google 로그인
│       │   ├── tracking/
│       │   │   ├── TrackingService.kt    # 포그라운드 위치 기록 서비스
│       │   │   ├── TrackingPrefs.kt      # 일시정지·자동 기록 상태 저장
│       │   │   ├── AutoRecorder.kt       # 움직임 감지 등록
│       │   │   ├── AutoSettings.kt       # 자동 기록 설정
│       │   │   ├── ActivityTransitionReceiver.kt # 움직임 감지 시 기록 시작
│       │   │   ├── PlaceStore.kt         # 장소 목록 저장
│       │   │   ├── GeofenceManager.kt    # 장소 감시 등록
│       │   │   ├── GeofenceReceiver.kt   # 도착·출발 처리와 알림
│       │   │   ├── BootReceiver.kt       # 재부팅·업데이트 후 다시 등록
│       │   │   ├── Perms.kt              # 권한 상태 확인
│       │   │   ├── RecordingTileService.kt # 빠른 설정 타일
│       │   │   └── RecordingWidget.kt    # 홈 화면 위젯
│       │   └── ui/
│       │       ├── AppRoot.kt            # 로그인 분기, 하단 탭
│       │       ├── LoginScreen.kt        # 로그인 화면
│       │       ├── HomeScreen.kt         # 홈 탭
│       │       ├── MainScreen.kt         # 기록 탭
│       │       ├── TrackingScreen.kt     # 권한 요청, 기록 시작·일시정지·종료
│       │       ├── TripListScreen.kt     # 목록 탭 (검색·필터·달력·가져오기)
│       │       ├── MonthCalendar.kt      # 달력 보기
│       │       ├── TripDetailScreen.kt   # 기록 상세
│       │       ├── TripEditScreen.kt     # 기록 편집 (자르기·구간 삭제·튄 점 정리)
│       │       ├── SummaryScreen.kt      # 요약 탭
│       │       ├── ReflectScreen.kt      # 회고 탭
│       │       ├── WeeklyReflectionSection.kt # 주간 회고
│       │       ├── DaySpendingSection.kt # 이 날의 지출, 가계부 로그인
│       │       ├── DayWeatherLine.kt     # 이 날의 날씨
│       │       ├── ReportScreen.kt       # 회고록 리포트
│       │       ├── InsightsScreen.kt     # 패턴 인사이트
│       │       ├── ReflectBackupButtons.kt # 회고 내보내기·가져오기
│       │       ├── ReminderTimeSheet.kt  # 회고 알림 시각 선택
│       │       ├── AutomationScreen.kt   # 자동 기록·장소 알림, 권한 점검
│       │       ├── PlaceEditScreen.kt    # 장소 추가·수정
│       │       ├── LaunchTarget.kt       # 알림에서 열 탭·날짜
│       │       ├── RouteDraw.kt          # 경로 모양 그리기
│       │       ├── TrashScreen.kt        # 휴지통
│       │       ├── TripMap.kt            # 카카오 지도 (경로·마커·내 위치)
│       │       ├── TripMapWithMarkers.kt # 마커 찍기·수정 UI
│       │       ├── SettingsScreen.kt     # 설정 탭
│       │       ├── StorageScreen.kt      # 저장 공간·백업
│       │       ├── LockScreen.kt         # 앱 잠금 화면
│       │       ├── OfflinePreview.kt     # 오프라인 경로 미리보기
│       │       ├── Connectivity.kt       # 네트워크 연결 상태
│       │       ├── AccountScreen.kt      # 계정·동기화·로그아웃
│       │       ├── ShareDialog.kt        # 공유 링크 대화상자
│       │       ├── BatteryOptimizationCard.kt # 배터리 최적화 안내
│       │       ├── MyLocation.kt         # 현재 위치 받기
│       │       ├── StatsRow.kt           # 거리·시간·속도 표시
│       │       ├── *Dialog.kt            # 이름·유형·마커·합치기·내보내기 대화상자
│       │       └── theme/                # 앱 테마
│       ├── res/                          # 앱·탭·마커·알림 아이콘, Pretendard 글꼴, 편집 미리보기 점
│       └── AndroidManifest.xml
├── docs/icon.svg                         # README용 앱 아이콘
└── gradle/libs.versions.toml             # 의존성 버전
```

## 시작하기

### 1. 설치

```bash
git clone https://github.com/MyLittleRengar/Baljachwi-app.git
```

Android Studio에서 `Baljachwi-app` 폴더를 엽니다.

### 2. 환경 변수

프로젝트 루트의 `local.properties` 파일에 아래 값을 추가합니다. 이 파일은 `.gitignore`에 포함되어 저장소에 올라가지 않습니다.

```properties
KAKAO_NATIVE_APP_KEY=your-kakao-native-app-key
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_KEY=your-anon-key
GOOGLE_WEB_CLIENT_ID=your-google-web-client-id.apps.googleusercontent.com
WEB_BASE_URL=https://your-baljachwi-web.vercel.app
CHAGOK_URL=https://your-chagok-project.supabase.co
CHAGOK_KEY=your-chagok-anon-key
```

| 값 | 용도 |
| --- | --- |
| `KAKAO_NATIVE_APP_KEY` | 카카오 지도 (카카오 디벨로퍼스에서 패키지명 `com.project.baljachwi`와 키 해시 등록 필요) |
| `SUPABASE_URL`, `SUPABASE_KEY` | 로그인과 동기화 |
| `GOOGLE_WEB_CLIENT_ID` | Google 로그인 (Google Cloud의 웹 클라이언트 ID, Supabase Google 공급자와 같은 값) |
| `WEB_BASE_URL` | 공유 링크 주소 (`<WEB_BASE_URL>/s/<token>`) |
| `CHAGOK_URL`, `CHAGOK_KEY` | 선택, 회고의 가계부 지출 연동 (차곡의 Supabase 프로젝트) |

> 디버그 빌드는 실행할 때 Logcat에 `KeyHash` 태그로 키 해시를 출력합니다. 이 값을 카카오 디벨로퍼스의 Android 키 해시에 등록하세요. 키 해시는 PC(디버그 키)마다 다릅니다.

### 3. 실행

```bash
./gradlew assembleDebug   # 디버그 APK 빌드
```

또는 Android Studio에서 `app`을 실행합니다. 카카오 지도 SDK 때문에 `armeabi-v7a`, `arm64-v8a`만 빌드하므로 x86 에뮬레이터에서는 동작하지 않을 수 있습니다.

### 4. 첫 실행 후 설정

1. Google 또는 이메일 계정으로 로그인합니다.
2. `기록 시작`을 누르고 **정확한 위치** 권한과 (Android 13 이상) **알림** 권한을 허용합니다.
3. 기록 탭의 안내 카드에서 **배터리 사용 제한 없음**을 설정합니다. 삼성 폰은 설정 → 배터리 → 백그라운드 사용 제한에서 발자취를 제한 목록에서 빼 주세요.
4. (선택) 설정에서 자동 기록·장소 알림, 실시간 업로드, 저녁 회고 알림을 켭니다. 가계부 연결은 회고 탭의 '이 날의 지출'에서 합니다.

## 데이터베이스

### Supabase

앱이 사용하는 Supabase 테이블과 함수는 다음과 같습니다.

| 테이블 | 용도 | 주요 컬럼 |
| --- | --- | --- |
| `trips` | 이동 기록(트립) | `id`, `name`, `started_at`, `ended_at`, `activity_type`, `share_token`, `share_expires_at`, `share_privacy_m`, `share_view_count`, `share_last_viewed_at`, `share_stop_on_end`, `deleted_at`(`0`이면 정상, 값이 있으면 휴지통) |
| `track_points` | 경로 위치 점 | `trip_id`, `latitude`, `longitude`, `accuracy`, `recorded_at`, `segment` |
| `place_markers` | 장소 마커 | `id`, `trip_id`, `latitude`, `longitude`, `title`, `memo`, `photo_path`, `created_at` |
| `daily_reflections` | 하루 회고 | `day`, `body`, `mood`(1~5), `emotions`, `updated_at` |
| `weekly_reflections` | 주간 회고 | `week_start`(일요일), `body` |

| RPC 함수 | 용도 |
| --- | --- |
| `set_share` | 공유 링크 켜기·끄기·새 토큰·만료·프라이버시 구역·종료 시 공유 중지 변경 (`p_trip_id`, `p_enable`, `p_regenerate`, `p_expires_at`, `p_privacy_m`, `p_stop_on_end`) |

> 스키마 SQL은 저장소에 포함되어 있지 않습니다. 위 표는 코드에서 사용하는 컬럼과 함수 기준입니다. 이동 기록의 시각 값은 밀리초 타임스탬프이고, 회고의 날짜는 `YYYY-MM-DD` 형식입니다.
> 가계부 지출은 차곡 Supabase 프로젝트의 `transactions`와 `categories`를 읽기만 합니다.

### 로컬 (Room, `baljachwi.db`, 버전 7)

| 테이블 | 용도 |
| --- | --- |
| `trips` | 기록, 동기화 상태(`isSynced`), 휴지통 시각(`deletedAt`), 통계 캐시(`distanceMeters`, `movingDistanceMeters`, `movingMillis`, 서버 미전송) |
| `track_points` | 위치 점, 구간 번호, 동기화 상태 |
| `place_markers` | 마커와 동기화 상태 |
| `reflections` | 하루 회고, 아직 올리지 않은 변경(`dirty`)·삭제(`deleted`) 표시 |
| `pending_deletions` | 서버 삭제 대기열 (지운 기록·마커, 편집해서 다시 올릴 기록의 점) |

## 권한

| 권한 | 용도 |
| --- | --- |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | 위치 기록, 내 위치 표시 |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` | 화면이 꺼져도 위치 기록을 이어가는 포그라운드 서비스 |
| `ACCESS_BACKGROUND_LOCATION` | 자동 기록과 장소 알림 (선택, '항상 허용') |
| `ACTIVITY_RECOGNITION` | 자동 기록의 움직임 감지 (선택) |
| `RECEIVE_BOOT_COMPLETED` | 재부팅 후 자동 기록·장소 감시 다시 등록 |
| `POST_NOTIFICATIONS` | 기록 중 알림, 기록 중단 알림, 장소 알림, 저녁 회고 알림 |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | 배터리 최적화 해제 요청 |
| `INTERNET` | 카카오 지도, Supabase 로그인과 동기화, 가계부 연동, 날씨 |
| `ACCESS_NETWORK_STATE` | 오프라인 여부 확인 (지도 대신 경로 미리보기) |

> 앱 화면에서 직접 기록을 시작할 때는 '항상 허용'이 없어도 됩니다. 자동 기록이나 장소 알림을 쓸 때만 허용하면 됩니다.
