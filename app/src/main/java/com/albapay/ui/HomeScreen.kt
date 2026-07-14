package com.albapay.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.albapay.data.AlbaStore
import com.albapay.data.GeofenceHelper
import com.albapay.data.LocationHelper
import com.albapay.data.PayCalc
import com.albapay.data.WorkRecord
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(store: AlbaStore) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    var lastRecord by remember { mutableStateOf<WorkRecord?>(null) }
    var showClockInDialog by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    val clockInAt = store.clockInAt.value
    val wage = store.hourlyWage.value
    val summary = PayCalc.monthSummary(
        store.records, YearMonth.now(), wage, store.wageIncludesJuhyu.value
    )
    val weekMin = PayCalc.weekMinutes(store.records, LocalDate.now())
    val workplaceSet = store.workLat.value != null

    // 실수령액 카운트업 애니메이션
    val headline = summary.net33
    val animated = remember { Animatable(0f) }
    LaunchedEffect(headline) {
        animated.animateTo(headline.toFloat(), tween(900))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = now.format(DateTimeFormatter.ofPattern("M월 d일 (E) HH:mm:ss", Locale.KOREAN)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // 이번 달 실수령 헤드라인
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "${YearMonth.now().monthValue}월 예상 실수령 · 3.3% 기준",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                PayCalc.formatWon(animated.value.toLong()),
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                "근무 ${PayCalc.formatDuration(summary.workMinutes)} · 세전 ${PayCalc.formatWon(summary.gross)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 출퇴근 원형 버튼
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (clockInAt != null) {
                val startTime = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(clockInAt), ZoneId.systemDefault()
                )
                val startMin = PayCalc.roundStart(startTime.hour * 60 + startTime.minute)
                val elapsedSecs = java.time.Duration.between(startTime, now).seconds.coerceAtLeast(0)
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE0574F))
                        .combinedClickable(
                            onClick = {
                                Toast.makeText(context, "길게 눌러야 퇴근돼요", Toast.LENGTH_SHORT).show()
                            },
                            onLongClick = {
                                val rec = store.clockOut(System.currentTimeMillis())
                                lastRecord = rec
                                GeofenceHelper.disarm(context)
                                if (rec != null) {
                                    LocationHelper.fetch(context) { loc ->
                                        if (loc != null) {
                                            store.attachEndLocation(rec.id, loc.latitude, loc.longitude)
                                        }
                                    }
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("퇴근", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3B0D0A))
                        Text(
                            String.format(
                                "%02d:%02d:%02d",
                                elapsedSecs / 3600, elapsedSecs / 60 % 60, elapsedSecs % 60
                            ),
                            fontSize = 15.sp,
                            color = Color(0xFF5A1512)
                        )
                    }
                }
                Text(
                    "출근 ${startTime.format(DateTimeFormatter.ofPattern("HH:mm"))} → ${PayCalc.formatTime(startMin)}부터 인정 · 길게 눌러 퇴근",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = {
                    store.cancelClockIn()
                    GeofenceHelper.disarm(context)
                }) {
                    Text("출근 취소", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable {
                            if (!LocationHelper.hasPermission(context)) {
                                val perms = mutableListOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                                if (Build.VERSION.SDK_INT >= 33) {
                                    perms.add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                permLauncher.launch(perms.toTypedArray())
                            }
                            showClockInDialog = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "출근",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Text(
                    "출근은 가까운 30분, 퇴근은 다음 30분 단위로 계산돼요",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                if (workplaceSet) "근무지 등록됨 · 출퇴근 위치가 자동으로 기록돼요"
                else "설정에서 근무지를 등록하면 GPS로 출퇴근을 확인할 수 있어요",
                style = MaterialTheme.typography.bodySmall,
                color = if (workplaceSet) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 이번 주 카드 (주휴수당 조건)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("이번 주 근무", fontWeight = FontWeight.Bold)
                Text(PayCalc.formatDuration(weekMin), fontSize = 20.sp)
                if (!store.wageIncludesJuhyu.value) {
                    val remain = 15 * 60 - weekMin
                    Text(
                        if (remain <= 0) "주휴수당 조건(주 15시간) 충족!"
                        else "주휴수당까지 ${PayCalc.formatDuration(remain)} 남음",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (remain <= 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 이번 달 상세 카드
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${YearMonth.now().monthValue}월 상세", fontWeight = FontWeight.Bold)
                SummaryRow("기본급 (시급 ${PayCalc.formatWon(wage.toLong())})", PayCalc.formatWon(summary.basePay))
                if (!store.wageIncludesJuhyu.value) {
                    SummaryRow("주휴수당", PayCalc.formatWon(summary.juhyuPay))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SummaryRow("세전 합계", PayCalc.formatWon(summary.gross), bold = true)
                Spacer(Modifier.height(4.dp))
                SummaryRow(
                    "3.3% 공제 시 (-${PayCalc.formatWon(summary.tax33)})",
                    PayCalc.formatWon(summary.net33)
                )
                SummaryRow(
                    "4대보험 공제 시 (-${PayCalc.formatWon(summary.gross - summary.net4)})",
                    PayCalc.formatWon(summary.net4)
                )
            }
        }
    }

    // 출근 시간 지정 다이얼로그
    if (showClockInDialog) {
        ClockInDialog(
            onDismiss = { showClockInDialog = false },
            onConfirm = { startMillis ->
                showClockInDialog = false
                store.clockIn(startMillis)
                LocationHelper.fetch(context) { loc ->
                    if (loc != null) {
                        store.setClockInLocation(loc.latitude, loc.longitude)
                    }
                }
                val lat = store.workLat.value
                val lng = store.workLng.value
                if (store.autoClockOut.value && lat != null && lng != null) {
                    GeofenceHelper.arm(context, lat, lng)
                }
            }
        )
    }

    // 퇴근 완료 다이얼로그
    lastRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { lastRecord = null },
            confirmButton = {
                TextButton(onClick = { lastRecord = null }) { Text("확인") }
            },
            title = { Text("퇴근 완료!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${PayCalc.formatTime(rec.startMin)} ~ ${PayCalc.formatTime(rec.endMin)}")
                    Text("근무 ${PayCalc.formatDuration(rec.workMinutes)}")
                    Text(
                        "일급 ${PayCalc.formatWon(PayCalc.payFor(rec.workMinutes, wage))} (세전)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

@Composable
private fun ClockInDialog(onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    var timeText by remember {
        mutableStateOf(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("출근 시간 확인") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it; error = null },
                    label = { Text("출근 시간 (HH:MM)") },
                    singleLine = true
                )
                Text(
                    "그대로 두면 지금 시간으로 출근돼요. 필요하면 직접 고쳐서 지정할 수 있어요.\n" +
                            "급여는 가까운 30분으로 반올림해 계산돼요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val m = Regex("^(\\d{1,2}):(\\d{2})$").find(timeText.trim())
                val h = m?.groupValues?.get(1)?.toIntOrNull()
                val min = m?.groupValues?.get(2)?.toIntOrNull()
                if (h == null || min == null || h > 23 || min > 59) {
                    error = "시간 형식을 확인해 주세요 (예: 17:55)"
                    return@TextButton
                }
                val millis = LocalDate.now().atTime(h, min)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                onConfirm(millis)
            }) { Text("출근") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        }
    )
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    }
}
