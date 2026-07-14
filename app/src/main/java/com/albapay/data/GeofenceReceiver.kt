package com.albapay.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.albapay.R
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

/**
 * 근무 중 근무지 50m를 벗어나면 자동 퇴근 처리하고 알림을 보낸다.
 */
class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        if (event.geofenceTransition != Geofence.GEOFENCE_TRANSITION_EXIT) return

        val store = AlbaStore.get(context)
        if (!store.autoClockOut.value) return
        if (store.clockInAt.value == null) return

        val record = store.clockOut(System.currentTimeMillis()) ?: return
        event.triggeringLocation?.let {
            store.attachEndLocation(record.id, it.latitude, it.longitude)
        }
        GeofenceHelper.disarm(context)
        notify(context, record)
    }

    private fun notify(context: Context, record: WorkRecord) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        "auto_clockout", "자동 퇴근", NotificationManager.IMPORTANCE_DEFAULT
                    )
                )
            }
            val notification = NotificationCompat.Builder(context, "auto_clockout")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("자동 퇴근 처리됨")
                .setContentText(
                    "근무지를 벗어나 퇴근으로 기록했어요. " +
                            "${PayCalc.formatTime(record.startMin)} ~ ${PayCalc.formatTime(record.endMin)} · " +
                            PayCalc.formatDuration(record.workMinutes)
                )
                .setAutoCancel(true)
                .build()
            nm.notify(1001, notification)
        } catch (e: Exception) {
        }
    }
}
