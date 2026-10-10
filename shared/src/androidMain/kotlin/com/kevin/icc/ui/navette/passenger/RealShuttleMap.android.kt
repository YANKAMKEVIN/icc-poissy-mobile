package com.kevin.icc.ui.navette.passenger

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.GeoPoint
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import androidx.compose.runtime.getValue
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

// Beautiful, clean light style
private const val STYLE_URL = "https://tiles.openfreemap.org/styles/bright"
private const val BUS_SOURCE = "bus-src"
private const val BUS_LAYER = "bus-lyr"

@Composable
actual fun RealShuttleMap(
    church: GeoPoint,
    station: GeoPoint,
    bus: BusPosition?,
    modifier: Modifier
) {
    val context = LocalContext.current
    remember { MapLibre.getInstance(context) }
    val mapView = rememberMapViewWithLifecycle()
    // setStyle must run once: while the style loads, each recomposition/poll would otherwise
    // request it again and add the church/station markers again.
    val styleRequested = remember { BooleanArray(1) }
    val latestBus by androidx.compose.runtime.rememberUpdatedState(bus)

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { mv ->
            mv.getMapAsync { map ->
                if (map.style == null || map.style?.isFullyLoaded == false) {
                    if (styleRequested[0]) return@getMapAsync
                    styleRequested[0] = true
                    map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                        // Add Church marker
                        val churchMarker = map.addMarker(org.maplibre.android.annotations.MarkerOptions()
                            .position(LatLng(church.lat, church.lng))
                            .title("Église"))
                        
                        // Add Station marker
                        val stationMarker = map.addMarker(org.maplibre.android.annotations.MarkerOptions()
                            .position(LatLng(station.lat, station.lng))
                            .title(station.label))

                        // Live Bus Source
                        // Empty until a bus is actually live (no phantom bus on the station).
                        style.addSource(GeoJsonSource(BUS_SOURCE, busFeatures(latestBus)))
                        
                        // Styled Bus Layer (Green pulse-like circle)
                        style.addLayer(CircleLayer(BUS_LAYER, BUS_SOURCE).withProperties(
                            PropertyFactory.circleColor(0xFF22C55E.toInt()),
                            PropertyFactory.circleRadius(8f),
                            PropertyFactory.circleStrokeColor(0xFFFFFFFF.toInt()),
                            PropertyFactory.circleStrokeWidth(3f)
                        ))
                        
                        fitCamera(map, church, station, latestBus)
                    }
                } else {
                    val source = map.style?.getSourceAs<GeoJsonSource>(BUS_SOURCE)
                    source?.setGeoJson(busFeatures(bus))
                    fitCamera(map, church, station, bus)
                }
            }
        }
    )
}

private fun busFeatures(bus: BusPosition?): FeatureCollection =
    if (bus == null) FeatureCollection.fromFeatures(emptyList<Feature>())
    else FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(bus.lng, bus.lat)))

private fun fitCamera(map: MapLibreMap, church: GeoPoint, station: GeoPoint, bus: BusPosition?) {
    val builder = LatLngBounds.Builder()
        .include(LatLng(church.lat, church.lng))
        .include(LatLng(station.lat, station.lng))
    if (bus != null) builder.include(LatLng(bus.lat, bus.lng))
    
    try {
        map.easeCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 120), 1000)
    } catch (e: Exception) {
        // Map not layouted yet
    }
}

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true))
            .apply { id = View.generateViewId() }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }
    return mapView
}
