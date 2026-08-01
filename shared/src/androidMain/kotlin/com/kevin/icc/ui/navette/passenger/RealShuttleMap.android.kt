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
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private const val BUS_SOURCE = "bus-src"

private class MapHolder {
    var map: MapLibreMap? = null
    var styleReady: Boolean = false
}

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
    val holder = remember { MapHolder() }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = { mv ->
            mv.getMapAsync { map ->
                holder.map = map
                if (!holder.styleReady) {
                    map.setStyle(Style.Builder().fromUri(STYLE_URL)) { style ->
                        // Static anchors.
                        style.addSource(pointSource("church-src", church.lng, church.lat))
                        style.addLayer(circleLayer("church-lyr", "church-src", 0xFF7E57C2.toInt()))
                        style.addSource(pointSource("station-src", station.lng, station.lat))
                        style.addLayer(circleLayer("station-lyr", "station-src", 0xFF1F4E79.toInt()))
                        // Live bus.
                        style.addSource(GeoJsonSource(BUS_SOURCE, busCollection(bus)))
                        style.addLayer(circleLayer("bus-lyr", BUS_SOURCE, 0xFF1E7A46.toInt(), radius = 9f))
                        holder.styleReady = true
                        fitCamera(map, church, station, bus)
                    }
                } else {
                    (map.style?.getSourceAs<GeoJsonSource>(BUS_SOURCE))?.setGeoJson(busCollection(bus))
                    fitCamera(map, church, station, bus)
                }
            }
        }
    )
}

private fun fitCamera(map: MapLibreMap, church: GeoPoint, station: GeoPoint, bus: BusPosition?) {
    // Fit all markers (church, station, bus) with padding. Falls back to a centered zoom if the
    // map view isn't measured yet.
    val builder = LatLngBounds.Builder()
        .include(LatLng(church.lat, church.lng))
        .include(LatLng(station.lat, station.lng))
    if (bus != null) builder.include(LatLng(bus.lat, bus.lng))
    val fitted = runCatching {
        map.easeCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 160))
    }.isSuccess
    if (!fitted) {
        val cLat = listOfNotNull(church.lat, station.lat, bus?.lat).average()
        val cLng = listOfNotNull(church.lng, station.lng, bus?.lng).average()
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(cLat, cLng), 11.0))
    }
}

private fun pointSource(id: String, lng: Double, lat: Double) =
    GeoJsonSource(id, Feature.fromGeometry(Point.fromLngLat(lng, lat)))

private fun busCollection(bus: BusPosition?): FeatureCollection =
    if (bus == null) FeatureCollection.fromFeatures(emptyList())
    else FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(bus.lng, bus.lat)))

private fun circleLayer(id: String, source: String, color: Int, radius: Float = 7f) =
    CircleLayer(id, source).withProperties(
        PropertyFactory.circleColor(color),
        PropertyFactory.circleRadius(radius),
        PropertyFactory.circleStrokeColor(0xFFFFFFFF.toInt()),
        PropertyFactory.circleStrokeWidth(2.5f)
    )

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val mapView = remember {
        // TextureView mode renders into the view hierarchy (composites in scroll containers and
        // is captured by screenshots), unlike the default SurfaceView.
        val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
        MapView(context, options).apply { id = View.generateViewId() }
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
            mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}
