package com.albapay.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

object PayCalc {

    // 4대보험 근로자 부담 요율 (2026년 기준)
    const val PENSION_RATE = 0.045          // 국민연금
    const val HEALTH_RATE = 0.03545         // 건강보험
    const val CARE_RATE_OF_HEALTH = 0.1295  // 장기요양보험 (건강보험료의 12.95%)
    const val EMPLOYMENT_RATE = 0.009       // 고용보험
    const val TAX_33 = 0.033                // 프리랜서 원천징수

    /** 출근: 가까운 30분으로 반올림. 4:55→5:00, 5:10→5:00, 5:20→5:30 */
    fun roundStart(min: Int): Int = (min + 15) / 30 * 30

    /** 퇴근: 다음 30분으로 올림. 11:10→11:30, 10:40~59→11:00 */
    fun ceilEnd(min: Int): Int = (min + 29) / 30 * 30

    /** 출근/퇴근 실제 시각으로 반올림 규칙을 적용한 기록 생성 */
    fun buildRecord(clockInMillis: Long, clockOutMillis: Long): WorkRecord {
        val zone = ZoneId.systemDefault()
        val start = LocalDateTime.ofInstant(Instant.ofEpochMilli(clockInMillis), zone)
        val end = LocalDateTime.ofInstant(Instant.ofEpochMilli(clockOutMillis), zone)
        val date = start.toLocalDate()
        val startMin = roundStart(start.hour * 60 + start.minute)
        val dayDiff = ChronoUnit.DAYS.between(date, end.toLocalDate()).toInt()
        var endMin = ceilEnd(end.hour * 60 + end.minute) + dayDiff * 1440
        if (endMin <= startMin) endMin = startMin + 30  // 최소 30분 인정
        return WorkRecord(System.currentTimeMillis(), date.toString(), startMin, endMin)
    }

    fun payFor(minutes: Int, wage: Int): Long = (minutes / 60.0 * wage).roundToLong()

    data class MonthSummary(
        val workMinutes: Int,
        val basePay: Long,
        val juhyuPay: Long,     // 주휴수당 (시급에 포함이면 0)
        val gross: Long,        // 세전 합계
        val tax33: Long,
        val net33: Long,        // 3.3% 공제 후
        val pension: Long,
        val health: Long,
        val care: Long,
        val employment: Long,
        val net4: Long          // 4대보험 공제 후
    )

    /**
     * 월 급여 요약.
     * 주휴수당: 주(월~일) 15시간 이상 근무 시 (주 근무시간/40, 최대 1) × 8시간 × 시급.
     * 해당 주의 일요일이 속한 달의 급여로 계산한다.
     */
    fun monthSummary(
        records: List<WorkRecord>,
        ym: YearMonth,
        wage: Int,
        includesJuhyu: Boolean
    ): MonthSummary {
        val monthRecords = records.filter { YearMonth.from(it.localDate) == ym }
        val minutes = monthRecords.sumOf { it.workMinutes }
        val basePay = payFor(minutes, wage)

        var juhyu = 0L
        if (!includesJuhyu) {
            var sunday = ym.atDay(1).with(DayOfWeek.SUNDAY)
            while (YearMonth.from(sunday) == ym) {
                val weekStart = sunday.minusDays(6)
                val weekMinutes = records
                    .filter { !it.localDate.isBefore(weekStart) && !it.localDate.isAfter(sunday) }
                    .sumOf { it.workMinutes }
                val weekHours = weekMinutes / 60.0
                if (weekHours >= 15.0) {
                    juhyu += (minOf(weekHours, 40.0) / 40.0 * 8.0 * wage).roundToLong()
                }
                sunday = sunday.plusDays(7)
            }
        }

        val gross = basePay + juhyu
        val tax33 = (gross * TAX_33).roundToLong()
        val pension = (gross * PENSION_RATE).roundToLong()
        val health = (gross * HEALTH_RATE).roundToLong()
        val care = (health * CARE_RATE_OF_HEALTH).roundToLong()
        val employment = (gross * EMPLOYMENT_RATE).roundToLong()

        return MonthSummary(
            workMinutes = minutes,
            basePay = basePay,
            juhyuPay = juhyu,
            gross = gross,
            tax33 = tax33,
            net33 = gross - tax33,
            pension = pension,
            health = health,
            care = care,
            employment = employment,
            net4 = gross - pension - health - care - employment
        )
    }

    /** anyDay가 속한 주(월~일)의 총 근무 분 */
    fun weekMinutes(records: List<WorkRecord>, anyDay: LocalDate): Int {
        val monday = anyDay.with(DayOfWeek.MONDAY)
        val sunday = anyDay.with(DayOfWeek.SUNDAY)
        return records
            .filter { !it.localDate.isBefore(monday) && !it.localDate.isAfter(sunday) }
            .sumOf { it.workMinutes }
    }

    /** 분 → "18:00" 표기. 자정을 넘으면 "25:30"처럼 표기 */
    fun formatTime(min: Int): String = String.format("%02d:%02d", min / 60, min % 60)

    /** 분 → "5시간 30분" 표기 */
    fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "${m}분"
            m == 0 -> "${h}시간"
            else -> "${h}시간 ${m}분"
        }
    }

    fun formatWon(value: Long): String = String.format("%,d원", value)

    /** 달력 칸용 축약 표기: 56,760 → "5.7만", 8,500 → "8,500" */
    fun formatCompactWon(value: Long): String =
        if (value >= 10000) String.format("%.1f만", value / 10000.0)
        else String.format("%,d", value)
}
