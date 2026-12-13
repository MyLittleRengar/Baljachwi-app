package com.project.baljachwi.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.kakao.vectormap.LatLng

fun hasLocationPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

/** 화면이 보이는 동안 현재 위치를 받아서 돌려줌 (권한이 없으면 null) */
@Composable
fun rememberMyLocation(enabled: Boolean): State<LatLng?> {
    val context = LocalContext.current
    val location = remember { mutableStateOf<LatLng?>(null) }
    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // 권한 팝업이나 설정 화면에서 돌아왔을 때 다시 확인
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = hasLocationPermission(context)
    }

    DisposableEffect(enabled, granted, lifecycleOwner) {
        if (!enabled || !granted) return@DisposableEffect onDispose { }

        val client = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location.value = LatLng.from(it.latitude, it.longitude) }
            }
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 5_000L)
            .setMinUpdateIntervalMillis(2_000L)
            .build()

        var started = false
        fun startUpdates() {
            if (started) return
            try {
                client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                started = true
            } catch (_: SecurityException) {
            }
        }
        fun stopUpdates() {
            if (!started) return
            client.removeLocationUpdates(callback)
            started = false
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> startUpdates()
                Lifecycle.Event.ON_STOP -> stopUpdates()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopUpdates()
        }
    }
    return location
}