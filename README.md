# AlbaPay (알바페이)

> 🇰🇷 [한국어 README](README.ko.md)

An Android app that tracks part-time work hours with one tap and calculates the expected monthly paycheck under **Korean labor rules** — weekly holiday allowance (주휴수당), freelancer withholding tax, and social insurance deductions.

Built with **Kotlin + Jetpack Compose**.

## Features

### 🏠 Home
- **Clock in / Clock out** with a single tap — the working state survives app restarts
- Time rounding rules (30-minute units):
  - Clock-in rounds to the nearest 30 min (4:55 → 5:00, 5:20 → 5:30)
  - Clock-out rounds up to the next 30 min (11:10 → 11:30)
  - Minimum 30 minutes credited; overnight shifts handled across midnight
- Weekly hours with an indicator for the 15-hour threshold that qualifies for weekly holiday allowance
- Expected monthly pay: total hours / base pay / holiday allowance / pre-tax / after 3.3% withholding / after social insurance

### 📅 Calendar
- Monthly view of worked days and hours
- Tap a date to edit, delete, or manually add records (manual entries skip rounding)
- **Export as PNG or CSV** — saved to gallery/downloads with a share sheet

### ⚙️ Settings
- Set an hourly wage once and it applies to every record (default: 2026 Korean minimum wage, ₩10,320)
- Toggle whether the wage already includes holiday allowance
- Tax guidance (3.3% freelancer withholding vs. ~9.4% social insurance)

## Pay Calculation (Korean labor law)

- **Weekly holiday allowance**: for 15+ hours/week (Mon–Sun), `(weekly hours ÷ 40, max 1) × 8h × hourly wage`
- **3.3%**: freelancer (business income) withholding
- **Social insurance (employee share)**: national pension 4.5% + health insurance 3.545% + long-term care (12.95% of health premium) + employment insurance 0.9%

## Project Structure

```
app/src/main/java/com/albapay/
├── data/
│   ├── AlbaStore.kt    # record/settings persistence (SharedPreferences + Gson)
│   ├── PayCalc.kt      # rounding rules, holiday allowance, tax math
│   └── ExportUtil.kt   # PNG/CSV generation, saving, sharing
└── ui/                 # Home / Calendar / Settings screens (Compose)
```

## Build

Open the project in **Android Studio** (Gradle 8.4, JDK 17) and run `assembleDebug`, or:

```bash
./gradlew assembleDebug
```

The APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.
