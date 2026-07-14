package com.albapay.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/**
 * 근무지 주변 50m 지오펜스.
 * 출근(직접 버튼) 시 등록되고, 근무지를 벗어나면 GeofenceReceiver가 자동 퇴근 처리한다.
 */
object GeofenceHelper {

    private const val GEOFENCE_ID = "albapay_workplace"

    fun hasBackgroundPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 29)
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        else LocationHelper.hasPermission(context)

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, GeofenceReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= 31)
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        else PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    /** 출근 시 호출: 근무지 이탈 감시 시작 */
    @SuppressLint("MissingPermission")
    fun arm(context: Context, lat: Double, lng: Double) {
        if (!LocationHelper.hasPermission(context) || !hasBackgroundPermission(context)) return
        try {
            val geofence = Geofence.Builder()
                .setRequestId(GEOFENCE_ID)
                .setCircularRegion(lat, lng, LocationHelper.VERIFY_RADIUS_M)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_EXIT)
                .build()
            val request = GeofencingRequest.Builder()
                .setInitialTrigger(0)
                .addGeofence(geofence)
                .build()
            LocationServices.getGeofencingClient(context)
                .addGeofences(request, pendingIntent(context))
        } catch (e: Exception) {
        }
    }

    /** 퇴근/출근취소 시 호출: 감시 해제 */
    fun disarm(context: Context) {
        try {
            LocationServices.getGeofencingClient(context)
                .removeGeofences(pendingIntent(context))
        } catch (e: Exception) {
        }
    }
}
