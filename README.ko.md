# 알바페이 (AlbaPay)

알바비 자동 계산 안드로이드 앱. Kotlin + Jetpack Compose.

## 주요 기능

### 홈
- **출근하기 / 퇴근하기 버튼**: 누르는 즉시 기록. 앱을 껐다 켜도 근무 중 상태 유지.
- 시간 계산 규칙 (30분 단위):
  - 출근: 가까운 30분으로 반올림 — 4:55 → 5:00, 5:10 → 5:00, 5:20 → 5:30
  - 퇴근: 다음 30분으로 올림 — 11:10 → 11:30, 10:40~59 → 11:00
  - 최소 30분 인정, 자정 넘김(밤샘 근무) 처리
- 이번 주 근무시간 + 주휴수당 조건(주 15시간) 충족 여부 표시
- 이번 달 예상 급여: 총 근무시간 / 기본급 / 주휴수당 / 세전 / 3.3% 공제 / 4대보험 공제

### 달력
- 월별 달력에서 일한 날과 시간 확인
- 날짜 선택 → 기록 수정 / 삭제 / 직접 추가 (직접 입력은 반올림 없이 저장)
- **이미지(PNG) / CSV 내보내기**: 갤러리·다운로드 폴더 저장 + 공유 시트

### 설정
- **시급 일괄 설정**: 한 번 저장하면 모든 기록에 자동 적용 (기본값: 2026년 최저시급 10,320원)
- 시급에 주휴수당 포함 여부 선택
- 세금 공제 기준 안내 (3.3% 원천징수 / 4대보험 약 9.4%)

## 급여 계산 기준 (한국)
- 주휴수당: 주(월~일) 15시간 이상 근무 시 `(주 근무시간 ÷ 40, 최대 1) × 8시간 × 시급`
- 3.3%: 프리랜서(사업소득) 원천징수
- 4대보험 근로자 부담: 국민연금 4.5% + 건강보험 3.545% + 장기요양(건강보험료의 12.95%) + 고용보험 0.9%

## 빌드

```powershell
$env:JAVA_HOME = "C:\Users\A\.jdks\jbr-17.0.14"
& "C:\Users\A\.gradle\wrapper\dists\gradle-8.4-bin\1w5dpkrfk8irigvoxmyhowfim\gradle-8.4\bin\gradle.bat" -p . assembleDebug
```

APK 위치: `app/build/outputs/apk/debug/app-debug.apk`

폰에 설치: APK 파일을 폰으로 복사(카톡 나에게 보내기, USB 등) → 파일 열기 → "출처를 알 수 없는 앱 설치" 허용 → 설치.

## 구조
- `app/src/main/java/com/albapay/data/AlbaStore.kt` — 기록/설정 저장 (SharedPreferences + Gson)
- `app/src/main/java/com/albapay/data/PayCalc.kt` — 반올림 규칙, 주휴수당, 세금 계산
- `app/src/main/java/com/albapay/data/ExportUtil.kt` — PNG/CSV 생성, 저장, 공유
- `app/src/main/java/com/albapay/ui/` — 홈 / 달력 / 설정 화면 (Compose)
