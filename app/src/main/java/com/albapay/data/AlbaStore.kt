package com.albapay.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.LocalDate

/**
 * 근무 기록 하나.
 * startMin/endMin은 자정 기준 분(minute). 자정을 넘겨 끝나면 endMin이 1440을 넘는다.
 * (예: 새벽 1시 퇴근 = 1500)
 */
data class WorkRecord(
    val id: Long,
    val date: String,   // 근무 시작 날짜 "2026-07-08"
    val startMin: Int,
    val endMin: Int,
    val startLat: Double? = null,  // 출근 버튼 누른 위치 (GPS)
    val startLng: Double? = null,
    val endLat: Double? = null,    // 퇴근 버튼 누른 위치
    val endLng: Double? = null
) {
    val workMinutes: Int get() = (endMin - startMin).coerceAtLeast(0)
    val localDate: LocalDate get() = LocalDate.parse(date)
}

/**
 * SharedPreferences 기반 저장소.
 * 시급은 기록에 저장하지 않고 전역 설정으로 두어, 시급을 바꾸면
 * 모든 기록의 급여가 자동으로 다시 계산된다 (= 일괄 적용).
 */
class AlbaStore private constructor(context: Context) {

    companion object {
        const val DEFAULT_WAGE = 10320  // 2026년 최저시급

        @Volatile
        private var instance: AlbaStore? = null

        /** 화면과 GeofenceReceiver가 같은 인스턴스를 공유하도록 싱글턴 */
        fun get(context: Context): AlbaStore =
            instance ?: synchronized(this) {
                instance ?: AlbaStore(context.applicationContext).also { instance = it }
            }
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences("albapay", Context.MODE_PRIVATE)
    private val gson = Gson()

    val records = mutableStateListOf<WorkRecord>()
    val hourlyWage = mutableStateOf(DEFAULT_WAGE)
    val wageIncludesJuhyu = mutableStateOf(false)   // 시급에 주휴수당 포함 여부
    val clockInAt = mutableStateOf<Long?>(null)     // 출근 버튼 누른 실제 시각 (epoch millis)
    val workLat = mutableStateOf<Double?>(null)     // 등록된 근무지 위치
    val workLng = mutableStateOf<Double?>(null)
    val autoClockOut = mutableStateOf(true)         // 근무지 이탈 시 자동 퇴근

    init {
        hourlyWage.value = prefs.getInt("wage", DEFAULT_WAGE)
        wageIncludesJuhyu.value = prefs.getBoolean("includesJuhyu", false)
        val t = prefs.getLong("clockInAt", -1L)
        clockInAt.value = if (t > 0) t else null
        workLat.value = prefs.getString("workLat", null)?.toDoubleOrNull()
        workLng.value = prefs.getString("workLng", null)?.toDoubleOrNull()
        autoClockOut.value = prefs.getBoolean("autoClockOut", true)
        prefs.getString("records", null)?.let { json ->
            val type = object : TypeToken<List<WorkRecord>>() {}.type
            records.addAll(gson.fromJson<List<WorkRecord>>(json, type))
        }
    }

    private fun saveRecords() {
        prefs.edit().putString("records", gson.toJson(records.toList())).apply()
    }

    fun setWage(wage: Int) {
        hourlyWage.value = wage
        prefs.edit().putInt("wage", wage).apply()
    }

    fun setIncludesJuhyu(value: Boolean) {
        wageIncludesJuhyu.value = value
        prefs.edit().putBoolean("includesJuhyu", value).apply()
    }

    fun clockIn(nowMillis: Long) {
        clockInAt.value = nowMillis
        prefs.edit().putLong("clockInAt", nowMillis).apply()
    }

    /** 출근 후 GPS가 잡히면 출근 위치를 기록해 둔다 (퇴근 시 기록에 합쳐짐) */
    fun setClockInLocation(lat: Double, lng: Double) {
        prefs.edit()
            .putString("clockInLat", lat.toString())
            .putString("clockInLng", lng.toString())
            .apply()
    }

    fun cancelClockIn() {
        clockInAt.value = null
        prefs.edit().remove("clockInAt").remove("clockInLat").remove("clockInLng").apply()
    }

    /** 퇴근 처리: 반올림 규칙을 적용한 기록을 만들어 저장하고 돌려준다. */
    fun clockOut(nowMillis: Long): WorkRecord? {
        val start = clockInAt.value ?: return null
        val record = PayCalc.buildRecord(start, nowMillis).copy(
            startLat = prefs.getString("clockInLat", null)?.toDoubleOrNull(),
            startLng = prefs.getString("clockInLng", null)?.toDoubleOrNull()
        )
        cancelClockIn()
        addRecord(record)
        return record
    }

    /** 퇴근 후 GPS가 잡히면 기록에 퇴근 위치를 붙인다 */
    fun attachEndLocation(id: Long, lat: Double, lng: Double) {
        val i = records.indexOfFirst { it.id == id }
        if (i >= 0) {
            records[i] = records[i].copy(endLat = lat, endLng = lng)
            saveRecords()
        }
    }

    fun setWorkplace(lat: Double, lng: Double) {
        workLat.value = lat
        workLng.value = lng
        prefs.edit().putString("workLat", lat.toString()).putString("workLng", lng.toString()).apply()
    }

    fun clearWorkplace() {
        workLat.value = null
        workLng.value = null
        prefs.edit().remove("workLat").remove("workLng").apply()
    }

    fun setAutoClockOut(value: Boolean) {
        autoClockOut.value = value
        prefs.edit().putBoolean("autoClockOut", value).apply()
    }

    fun addRecord(record: WorkRecord) {
        records.add(record)
        records.sortWith(compareBy({ it.date }, { it.startMin }))
        saveRecords()
    }

    fun updateRecord(record: WorkRecord) {
        val i = records.indexOfFirst { it.id == record.id }
        if (i >= 0) {
            records[i] = record
            records.sortWith(compareBy({ it.date }, { it.startMin }))
            saveRecords()
        }
    }

    fun deleteRecord(id: Long) {
        records.removeAll { it.id == id }
        saveRecords()
    }
}
