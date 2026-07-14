package com.albapay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albapay.data.AlbaStore
import com.albapay.data.GeofenceHelper
import com.albapay.data.LocationHelper
import com.albapay.data.PayCalc

@Composable
fun SettingsScreen(store: AlbaStore) {
    val context = LocalContext.current
    var wageText by remember { mutableStateOf(store.hourlyWage.value.toString()) }
    var saved by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            Toast.makeText(context, "권한 허용됨. 다시 등록 버튼을 눌러 주세요", Toast.LENGTH_SHORT).show()
        }
    }

    val bgPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "자동 퇴근은 위치 권한을 '항상 허용'으로 해야 작동해요",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun registerWorkplace() {
        if (!LocationHelper.hasPermission(context)) {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        locating = true
        LocationHelper.fetch(context) { loc ->
            locating = false
            if (loc != null) {
                store.setWorkplace(loc.latitude, loc.longitude)
                Toast.makeText(context, "현재 위치를 근무지로 등록했어요", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "위치를 가져오지 못했어요. 잠시 후 다시 시도해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("설정", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // 시급 설정
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("시급", fontWeight = FontWeight.Bold)
                Text(
                    "한 번 저장하면 지금까지의 모든 기록에 자동으로 적용됩니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = wageText,
                    onValueChange = { wageText = it.filter { c -> c.isDigit() }; saved = false },
                    label = { Text("시급 (원)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            wageText = AlbaStore.DEFAULT_WAGE.toString()
                            saved = false
                        },
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Text("최저시급")
                    }
                    OutlinedButton(
                        onClick = {
                            wageText = ((wageText.toIntOrNull() ?: 0) - 100).coerceAtLeast(0).toString()
                            saved = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("-100")
                    }
                    OutlinedButton(
                        onClick = {
                            wageText = ((wageText.toIntOrNull() ?: 0) + 100).toString()
                            saved = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+100")
                    }
                }
                Button(
                    onClick = {
                        wageText.toIntOrNull()?.let {
                            if (it > 0) {
                                store.setWage(it)
                                saved = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (saved) "저장 완료!" else "저장")
                }
                Text(
                    "현재 적용 중: ${PayCalc.formatWon(store.hourlyWage.value.toLong())}" +
                            " (2026년 최저시급 ${PayCalc.formatWon(AlbaStore.DEFAULT_WAGE.toLong())})",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // 주휴수당 포함 여부
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("시급에 주휴수당 포함", fontWeight = FontWeight.Bold)
                    Switch(
                        checked = store.wageIncludesJuhyu.value,
                        onCheckedChange = { store.setIncludesJuhyu(it) }
                    )
                }
                Text(
                    if (store.wageIncludesJuhyu.value)
                        "시급에 주휴수당이 이미 포함되어 있어 따로 계산하지 않습니다."
                    else
                        "주 15시간 이상 근무한 주는 주휴수당을 자동으로 계산해 월급에 더합니다.\n" +
                                "계산식: (주 근무시간 ÷ 40, 최대 1) × 8시간 × 시급",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 근무지 GPS 등록
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("근무지 등록 (GPS)", fontWeight = FontWeight.Bold)
                Text(
                    "알바하는 곳에서 아래 버튼을 한 번 눌러 두면, 출근·퇴근할 때 위치가 함께 " +
                            "기록되고 달력에서 근무지 50m 이내인지 확인할 수 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val lat = store.workLat.value
                val lng = store.workLng.value
                if (lat != null && lng != null) {
                    Text(
                        String.format("등록됨: %.5f, %.5f", lat, lng),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { registerWorkplace() },
                    enabled = !locating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when {
                            locating -> "위치 확인 중..."
                            lat != null -> "현재 위치로 다시 등록"
                            else -> "현재 위치를 근무지로 등록"
                        }
                    )
                }
                if (lat != null) {
                    TextButton(onClick = { store.clearWorkplace() }) {
                        Text("근무지 지우기", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // 자동 퇴근
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("자동 퇴근 (GPS)", fontWeight = FontWeight.Bold)
                    Switch(
                        checked = store.autoClockOut.value,
                        onCheckedChange = { on ->
                            store.setAutoClockOut(on)
                            if (on && Build.VERSION.SDK_INT >= 29 &&
                                !GeofenceHelper.hasBackgroundPermission(context)
                            ) {
                                bgPermLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                            }
                        }
                    )
                }
                Text(
                    "근무 중에 등록된 근무지에서 50m 이상 벗어나면 자동으로 퇴근 처리하고 " +
                            "알림을 보내요. 퇴근 시간은 벗어난 시각 기준으로 30분 올림 계산돼요.\n\n" +
                            "출근은 자동으로 되지 않아요 — 항상 직접 출근 버튼을 눌러야 해요.\n\n" +
                            "작동 조건: 근무지 등록 + 위치 권한 '항상 허용'. " +
                            "물론 근무 중에 퇴근 버튼을 길게 눌러 직접 퇴근할 수도 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 세금 안내
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("세금 공제 안내", fontWeight = FontWeight.Bold)
                Text(
                    "홈 화면에서 두 가지 공제 방식을 모두 보여줍니다.\n\n" +
                            "• 3.3%: 프리랜서(사업소득) 원천징수. 다음 해 5월 종합소득세 신고로 " +
                            "대부분 환급받을 수 있어요.\n\n" +
                            "• 4대보험 (근로자 부담 약 9.4%):\n" +
                            "  국민연금 4.5% + 건강보험 3.545%\n" +
                            "  + 장기요양보험 (건강보험료의 12.95%)\n" +
                            "  + 고용보험 0.9%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 시간 계산 규칙 안내
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("출퇴근 시간 계산 규칙", fontWeight = FontWeight.Bold)
                Text(
                    "• 출근: 가까운 30분으로 반올림\n" +
                            "  (4:55 → 5:00 / 5:10 → 5:00 / 5:20 → 5:30)\n\n" +
                            "• 퇴근: 다음 30분으로 올림\n" +
                            "  (11:10 → 11:30 / 10:40~59 → 11:00)\n\n" +
                            "• 달력에서 직접 수정한 시간은 반올림 없이 그대로 저장됩니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
