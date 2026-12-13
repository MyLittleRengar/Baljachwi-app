package com.project.baljachwi.ui

import android.graphics.Color
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kakao.vectormap.KakaoMap
import com.kakao.vectormap.KakaoMapReadyCallback
import com.kakao.vectormap.LatLng
import com.kakao.vectormap.MapLifeCycleCallback
import com.kakao.vectormap.MapView
import com.kakao.vectormap.camera.CameraUpdateFactory
import com.kakao.vectormap.label.LabelOptions
import com.kakao.vectormap.label.LabelStyle
import com.kakao.vectormap.label.LabelStyles
import com.kakao.vectormap.route.RouteLineOptions
import com.kakao.vectormap.route.RouteLineSegment
import com.kakao.vectormap.route.RouteLineStyle
import com.kakao.vectormap.route.RouteLineStyles
import com.kakao.vectormap.route.RouteLineStylesSet
import com.project.baljachwi.R
import com.project.baljachwi.data.PlaceMarker
import com.project.baljachwi.data.TrackPoint

@Composable
fun TripMap(
    tripId: String?,
    points: List<TrackPoint>,
    markers: List<PlaceMarker>,
    modifier: Modifier = Modifier,
    fitAll: Boolean = false,
    myLocation: LatLng? = null,
    ghostPoints: List<LatLng> = emptyList(),
    recenterTick: Int = 0,
    onMapClick: (LatLng) -> Unit = {},
    onMapLongClick: (LatLng) -> Unit = {},
    onMarkerClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val mapView = remember { MapView(context) }
    var kakaoMap by remember { mutableStateOf<KakaoMap?>(null) }
    var markerStyles by remember { mutableStateOf<LabelStyles?>(null) }
    var myStyles by remember { mutableStateOf<LabelStyles?>(null) }
    var centeredTripId by remember { mutableStateOf<String?>(null) }
    var centeredOnMe by remember { mutableStateOf(false) }
    val latestOnMapClick by rememberUpdatedState(onMapClick)
    val latestOnMapLongClick by rememberUpdatedState(onMapLongClick)
    val latestOnMarkerClick by rememberUpdatedState(onMarkerClick)
    var ghostStyles by remember { mutableStateOf<LabelStyles?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.resume()
                Lifecycle.Event.ON_PAUSE -> mapView.pause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.finish() // 탭 전환 등으로 화면에서 빠질 때 지도 정리
        }
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                start(
                    object : MapLifeCycleCallback() {
                        override fun onMapDestroy() {}
                        override fun onMapError(error: Exception) {
                            Log.e("TripMap", "지도 오류", error)
                        }
                    },
                    object : KakaoMapReadyCallback() {
                        override fun onMapReady(map: KakaoMap) {
                            kakaoMap = map
                        }

                        override fun getPosition(): LatLng = LatLng.from(37.5665, 126.9780)
                        override fun getZoomLevel(): Int = 15
                    }
                )
            }
        }
    )

    LaunchedEffect(kakaoMap) {
        val map = kakaoMap ?: return@LaunchedEffect
        val pin = ContextCompat.getDrawable(context, R.drawable.ic_marker)!!.toBitmap(96, 96)
        markerStyles = map.labelManager?.addLabelStyles(
            LabelStyles.from(LabelStyle.from(pin).setAnchorPoint(0.5f, 1.0f))
        )
        val dot = ContextCompat.getDrawable(context, R.drawable.ic_my_location)!!.toBitmap(72, 72)
        myStyles = map.labelManager?.addLabelStyles(
            LabelStyles.from(LabelStyle.from(dot).setAnchorPoint(0.5f, 0.5f))
        )
        val ghost = ContextCompat.getDrawable(context, R.drawable.ic_ghost_dot)!!.toBitmap(36, 36)
        ghostStyles = map.labelManager?.addLabelStyles(
            LabelStyles.from(LabelStyle.from(ghost).setAnchorPoint(0.5f, 0.5f))
        )
        map.setOnMapClickListener(KakaoMap.OnMapClickListener { _, position, _, _ ->
            latestOnMapClick(position)
        })
        // 마커를 탭하면 true를 돌려줘서, 지도 탭 이벤트(마커 추가)까지 같이 실행되지 않게 함
        map.setOnLabelClickListener(KakaoMap.OnLabelClickListener { _, _, label ->
            latestOnMarkerClick(label.labelId)
            true
        })
        map.setOnTerrainLongClickListener(KakaoMap.OnTerrainLongClickListener { _, position, _ ->
            latestOnMapLongClick(position)
            true
        })
    }

    LaunchedEffect(kakaoMap, markerStyles, myStyles, ghostStyles, points, markers, myLocation, ghostPoints) {
    val map = kakaoMap ?: return@LaunchedEffect

        // 경로: 구간(일시정지/재시작)마다 따로 그려서 끊긴 곳이 이어지지 않게 함
        val routeLayer = map.routeLineManager?.layer
        routeLayer?.removeAll()
        val stylesSet = RouteLineStylesSet.from(
            RouteLineStyles.from(RouteLineStyle.from(14f, Color.parseColor("#1E88E5"), 2f, Color.WHITE))
        )
        points.groupBy { it.segment }.values.forEach { seg ->
            if (seg.size >= 2) {
                val segment = RouteLineSegment.from(seg.map { LatLng.from(it.latitude, it.longitude) })
                    .setStyles(stylesSet.getStyles(0))
                routeLayer?.addRouteLine(RouteLineOptions.from(segment).setStylesSet(stylesSet))
            }
        }

        val labelLayer = map.labelManager?.layer
        labelLayer?.removeAll()
        val styles = markerStyles
        if (styles != null) {
            markers.forEach { m ->
                labelLayer?.addLabel(
                    LabelOptions.from(m.id, LatLng.from(m.latitude, m.longitude))
                        .setStyles(styles)
                        .setClickable(true)
                )
            }
        }
        val mine = myStyles
        if (mine != null && myLocation != null) {
            labelLayer?.addLabel(
                LabelOptions.from("me", myLocation).setStyles(mine).setClickable(false)
            )
        }
        val gs = ghostStyles
        if (gs != null) {
            ghostPoints.forEachIndexed { i, g ->
                labelLayer?.addLabel(LabelOptions.from("g$i", g).setStyles(gs).setClickable(false))
            }
        }

        if (points.isNotEmpty() && centeredTripId != tripId) {
            if (fitAll && points.size >= 2) {
                map.moveCamera(
                    CameraUpdateFactory.fitMapPoints(
                        points.map { LatLng.from(it.latitude, it.longitude) }.toTypedArray(),
                        100
                    )
                )
            } else {
                val p = points.last()
                map.moveCamera(
                    CameraUpdateFactory.newCenterPosition(LatLng.from(p.latitude, p.longitude), 16)
                )
            }
            centeredTripId = tripId
        } else if (points.isEmpty() && myLocation != null && !centeredOnMe) {
            // 기록이 없을 때는 처음 한 번 내 위치로 이동
            map.moveCamera(CameraUpdateFactory.newCenterPosition(myLocation, 16))
            centeredOnMe = true
        }
    }

    // "내 위치" 버튼을 눌렀을 때
    LaunchedEffect(recenterTick) {
        val map = kakaoMap ?: return@LaunchedEffect
        val me = myLocation ?: return@LaunchedEffect
        if (recenterTick > 0) {
            map.moveCamera(CameraUpdateFactory.newCenterPosition(me, 16))
        }
    }
}