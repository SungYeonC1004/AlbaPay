package com.albapay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.albapay.data.AlbaStore
import com.albapay.data.ExportUtil
import com.albapay.data.LocationHelper
import com.albapay.data.PayCalc
import com.albapay.data.WorkRecord
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(store: AlbaStore) {
    var ym by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var editing by remember { mutableStateOf<WorkRecord?>(null) }
    var adding by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val wage = store.hourlyWage.value
    val recordsByDate = store.records.groupBy { it.date }
    val summary = PayCalc.monthSummary(store.records, ym, wage, store.wageIncludesJuhyu.value)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 월 이동 헤더
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { ym = ym.minusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "이전 달")
            }
            Text(
                "${ym.year}년 ${ym.monthValue}월",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    ym = YearMonth.now()
                    selected = LocalDate.now()
                }) {
                    Text("오늘", color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { ym = ym.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "다음 달")
                }
            }
        }

        // 요일 헤더 (일요일 시작)
        Row(Modifier.fillMaxWidth()) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { i, day ->
                Text(
                    day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (i) {
                        0 -> Color(0xFFFF8A80)
                        6 -> Color(0xFF82B1FF)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        // 날짜 그리드
        val firstDay = ym.atDay(1)
        val offset = firstDay.dayOfWeek.value % 7  // 일요일=0
        val totalCells = offset + ym.lengthOfMonth()
        val rows = (totalCells + 6) / 7
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val cell = row * 7 + col
                    val dayNum = cell - offset + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (dayNum in 1..ym.lengthOfMonth()) {
                            val date = ym.atDay(dayNum)
                            val dayRecords = recordsByDate[date.toString()]
                            val isSelected = date == selected
                            val isToday = date == LocalDate.now()
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { selected = date }
                                    .padding(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                else -> Color.Transparent
                                            },
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "$dayNum",
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (dayRecords != null) {
                                    val dayPay = dayRecords.sumOf {
                                        PayCalc.payFor(it.workMinutes, wage)
                                    }
                                    Text(
                                        PayCalc.formatCompactWon(dayPay),
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 월 합계
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${ym.monthValue}월 합계: ${PayCalc.formatDuration(summary.workMinutes)} · 세전 ${PayCalc.formatWon(summary.gross)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "3.3% 공제 ${PayCalc.formatWon(summary.net33)} · 4대보험 공제 ${PayCalc.formatWon(summary.net4)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 선택한 날짜의 기록
        Text(
            "${selected.monthValue}월 ${selected.dayOfMonth}일 기록",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        val dayRecords = recordsByDate[selected.toString()] ?: emptyList()
        if (dayRecords.isEmpty()) {
            Text(
                "기록이 없습니다",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        dayRecords.forEach { rec ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${PayCalc.formatTime(rec.startMin)} ~ ${PayCalc.formatTime(rec.endMin)}",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${PayCalc.formatDuration(rec.workMinutes)} · ${PayCalc.formatWon(PayCalc.payFor(rec.workMinutes, wage))}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        GpsStatusText(store, rec)
                    }
                    IconButton(onClick = { editing = rec }) {
                        Icon(Icons.Filled.Edit, contentDescription = "수정")
                    }
                    IconButton(onClick = { store.deleteRecord(rec.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "삭제")
                    }
                }
            }
        }
        OutlinedButton(
            onClick = { adding = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("+ 기록 추가")
        }

        // 내보내기
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    ExportUtil.exportImage(
                        context, store.records.toList(), ym, wage, store.wageIncludesJuhyu.value
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("이미지 내보내기")
            }
            OutlinedButton(
                onClick = {
                    ExportUtil.exportCsv(
                        context, store.records.toList(), ym, wage, store.wageIncludesJuhyu.value
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("CSV 내보내기")
            }
        }
    }

    if (editing != null || adding) {
        RecordDialog(
            initial = editing,
            onDismiss = { editing = null; adding = false },
            onSave = { startMin, endMin ->
                val old = editing
                if (old != null) {
                    store.updateRecord(old.copy(startMin = startMin, endMin = endMin))
                } else {
                    store.addRecord(
                        WorkRecord(System.currentTimeMillis(), selected.toString(), startMin, endMin)
                    )
                }
                editing = null
                adding = false
            }
        )
    }
}

/** 기록의 GPS 인증 상태 표시 (근무지 등록 + 위치 기록이 있을 때만) */
@Composable
private fun GpsStatusText(store: AlbaStore, rec: WorkRecord) {
    val workLat = store.workLat.value ?: return
    val workLng = store.workLng.value ?: return
    val distances = mutableListOf<Float>()
    if (rec.startLat != null && rec.startLng != null) {
        distances.add(LocationHelper.distanceMeters(rec.startLat, rec.startLng, workLat, workLng))
    }
    if (rec.endLat != null && rec.endLng != null) {
        distances.add(LocationHelper.distanceMeters(rec.endLat, rec.endLng, workLat, workLng))
    }
    if (distances.isEmpty()) {
        Text(
            "GPS 기록 없음",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val minDist = distances.min()
    if (minDist <= LocationHelper.VERIFY_RADIUS_M) {
        Text(
            "근무지 인증 ✓",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    } else {
        Text(
            "근무지에서 ${minDist.toInt()}m 지점에서 기록됨",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFFB74D)
        )
    }
}

/** "18:00" 또는 "9:30" 형식을 자정 기준 분으로. 잘못된 형식이면 null */
private fun parseTime(text: String): Int? {
    val m = Regex("^(\\d{1,2}):(\\d{2})$").find(text.trim()) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    if (h > 29 || min > 59) return null
    return h * 60 + min
}

@Composable
private fun RecordDialog(
    initial: WorkRecord?,
    onDismiss: () -> Unit,
    onSave: (startMin: Int, endMin: Int) -> Unit
) {
    var startText by remember {
        mutableStateOf(initial?.let { PayCalc.formatTime(it.startMin) } ?: "18:00")
    }
    var endText by remember {
        mutableStateOf(initial?.let { PayCalc.formatTime(it.endMin) } ?: "23:00")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) "기록 수정" else "기록 추가") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text("시작 (예: 18:00)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it },
                    label = { Text("종료 (예: 23:00, 새벽 1시는 25:00)") },
                    singleLine = true
                )
                Text(
                    "직접 입력한 시간은 반올림 없이 그대로 저장됩니다",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = parseTime(startText)
                var e = parseTime(endText)
                if (s == null || e == null || s >= 1440) {
                    error = "시간 형식을 확인해 주세요 (HH:MM)"
                    return@TextButton
                }
                if (e <= s) e += 1440  // 자정 넘김으로 처리
                onSave(s, e)
            }) { Text("저장") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        }
    )
}
