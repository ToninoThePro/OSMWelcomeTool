package com.antoninofaro.welcometool.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import androidx.compose.ui.tooling.preview.Preview
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme

private const val OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/bright"

@Suppress("DEPRECATION")
@Composable
fun BBoxMiniMap(
    minLon: Double?,
    minLat: Double?,
    maxLon: Double?,
    maxLat: Double?,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clipToBounds()
        ) {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val isInspectionMode = LocalInspectionMode.current

            if (isInspectionMode) {
                // Return a placeholder box in Compose Preview because MapLibre attempts to access 
                // context.getFilesDir(), which is null in preview mode and throws NPE.
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Map Preview Mode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (minLon != null && minLat != null && maxLon != null && maxLat != null) {
                val mapView = remember {
                    val options = MapLibreMapOptions.createFromAttributes(context)
                        .textureMode(true)
                    MapView(context, options).apply {
                        onCreate(null)
                        onStart()
                        onResume()
                    }
                }

                DisposableEffect(lifecycleOwner, mapView) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> mapView.onStart()
                            Lifecycle.Event.ON_RESUME -> mapView.onResume()
                            Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                            Lifecycle.Event.ON_STOP -> mapView.onStop()
                            Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        mapView.onPause()
                        mapView.onStop()
                        mapView.onDestroy()
                    }
                }

                AndroidView(
                    factory = { mapView },
                    modifier = Modifier.fillMaxSize(),
                    update = { view ->
                        view.getMapAsync { map ->
                            val updateContent = { _: Style ->
                                map.uiSettings.isAttributionEnabled = true
                                map.uiSettings.isLogoEnabled = true
                                map.uiSettings.setAllGesturesEnabled(false)

                                map.setMaxZoomPreference(18.0)

                                val actualMinLat = minOf(minLat, maxLat)
                                val actualMaxLat = maxOf(minLat, maxLat)
                                val actualMinLon = minOf(minLon, maxLon)
                                val actualMaxLon = maxOf(minLon, maxLon)

                                val latSpan = actualMaxLat - actualMinLat
                                val lonSpan = actualMaxLon - actualMinLon
                                val centerLat = (actualMinLat + actualMaxLat) / 2.0
                                val centerLon = (actualMinLon + actualMaxLon) / 2.0

                                val isSinglePoint = latSpan < 1e-6 && lonSpan < 1e-6

                                map.clear()

                                if (isSinglePoint) {
                                    val icon = IconFactory.getInstance(context).defaultMarker()
                                    val markerOptions = MarkerOptions()
                                        .position(LatLng(centerLat, centerLon))
                                        .icon(icon)
                                    if (!label.isNullOrBlank()) {
                                        markerOptions.title(label)
                                    }
                                    map.addMarker(markerOptions)

                                    map.moveCamera(
                                        CameraUpdateFactory.newLatLngZoom(
                                            LatLng(centerLat, centerLon),
                                            17.0
                                        )
                                    )
                                } else {
                                    val polyline = PolylineOptions()
                                        .add(LatLng(actualMinLat, actualMinLon))
                                        .add(LatLng(actualMinLat, actualMaxLon))
                                        .add(LatLng(actualMaxLat, actualMaxLon))
                                        .add(LatLng(actualMaxLat, actualMinLon))
                                        .add(LatLng(actualMinLat, actualMinLon))
                                        .color(android.graphics.Color.argb(0xFF, 0xFF, 0x77, 0x00))
                                        .width(2f * view.context.resources.displayMetrics.density)

                                    map.addPolyline(polyline)

                                    val maxSpan = maxOf(latSpan, lonSpan)
                                    val multiplier = when {
                                        maxSpan < 0.0005 -> 4.0   // <50m: 4x context
                                        maxSpan < 0.002 -> 3.0    // 50m-200m: 3x context
                                        maxSpan < 0.01 -> 2.0     // 200m-1km: 2x context
                                        else -> 1.4               // >1km: 1.4x context
                                    }

                                    val minCameraSpan =
                                        0.0008 // ~80m minimum camera span for context
                                    val cameraLatSpan = maxOf(latSpan * multiplier, minCameraSpan)
                                    val cameraLonSpan = maxOf(lonSpan * multiplier, minCameraSpan)

                                    val cameraMinLat = centerLat - cameraLatSpan / 2.0
                                    val cameraMaxLat = centerLat + cameraLatSpan / 2.0
                                    val cameraMinLon = centerLon - cameraLonSpan / 2.0
                                    val cameraMaxLon = centerLon + cameraLonSpan / 2.0

                                    val bounds = LatLngBounds.Builder()
                                        .include(LatLng(cameraMinLat, cameraMinLon))
                                        .include(LatLng(cameraMaxLat, cameraMaxLon))
                                        .build()

                                    map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 60))
                                }
                            }

                            val currentStyle = map.style
                            if (currentStyle != null && currentStyle.isFullyLoaded) {
                                updateContent(currentStyle)
                            } else {
                                val styleBuilder = Style.Builder().fromUri(OPENFREEMAP_STYLE_URL)
                                map.setStyle(styleBuilder) { style ->
                                    updateContent(style)
                                }
                            }
                        }
                    }
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Map preview not available",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (label != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(bottomEnd = 6.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Preview(name = "BBoxMiniMap Preview", showBackground = true)
@Composable
fun BBoxMiniMapPreview() {
    WelcomeToolTheme {
        BBoxMiniMap(
            minLon = 12.4827,
            minLat = 41.8931,
            maxLon = 12.4927,
            maxLat = 41.9031,
            modifier = Modifier.padding(16.dp),
            label = "Rome Center"
        )
    }
}

@Preview(name = "BBoxMiniMap No Data", showBackground = true)
@Composable
fun BBoxMiniMapPreview_NoData() {
    WelcomeToolTheme {
        BBoxMiniMap(
            minLon = null,
            minLat = null,
            maxLon = null,
            maxLat = null,
            modifier = Modifier.padding(16.dp),
            label = null
        )
    }
}

@Composable
fun BBoxMiniMap(
    bboxString: String?,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val parts = bboxString?.split(",")?.mapNotNull { it.trim().toDoubleOrNull() }
    val minLon = parts?.getOrNull(0)
    val minLat = parts?.getOrNull(1)
    val maxLon = parts?.getOrNull(2)
    val maxLat = parts?.getOrNull(3)

    BBoxMiniMap(
        minLon = minLon,
        minLat = minLat,
        maxLon = maxLon,
        maxLat = maxLat,
        modifier = modifier,
        label = label
    )
}
