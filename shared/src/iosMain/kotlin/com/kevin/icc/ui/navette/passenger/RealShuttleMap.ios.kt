package com.kevin.icc.ui.navette.passenger

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.GeoPoint
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.MapKit.MKAnnotationProtocol
import platform.MapKit.MKCoordinateRegionMakeWithDistance
import platform.MapKit.MKMapView
import platform.MapKit.MKPointAnnotation
import platform.MapKit.MKMapRectMake
import platform.MapKit.MKMapPointForCoordinate
import platform.MapKit.MKMapRectUnion
import platform.MapKit.MKMapRectNull
import platform.MapKit.MKMapRect

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun RealShuttleMap(
    church: GeoPoint,
    station: GeoPoint,
    bus: BusPosition?,
    modifier: Modifier
) {
    // Create markers
    val churchAnn = remember { MKPointAnnotation().apply { 
        setCoordinate(CLLocationCoordinate2DMake(church.lat, church.lng))
        setTitle("Église")
    } }
    val stationAnn = remember { MKPointAnnotation().apply { 
        setCoordinate(CLLocationCoordinate2DMake(station.lat, station.lng))
        setTitle(station.label)
    } }
    val busAnn = remember { MKPointAnnotation() }

    UIKitView(
        factory = {
            MKMapView().apply {
                addAnnotation(churchAnn)
                addAnnotation(stationAnn)
                if (bus != null) addAnnotation(busAnn)
            }
        },
        update = { view ->
            if (bus != null) {
                busAnn.setCoordinate(CLLocationCoordinate2DMake(bus.lat, bus.lng))
                busAnn.setTitle("Navette")
                if (view.annotations.contains(busAnn).not()) view.addAnnotation(busAnn)
            } else {
                view.removeAnnotation(busAnn)
            }
            
            // Zoom to fit all annotations — MapKit computes the bounding rect + padding for us.
            val toShow = mutableListOf<MKPointAnnotation>(churchAnn, stationAnn)
            if (bus != null) toShow.add(busAnn)
            view.showAnnotations(toShow, animated = true)
        },
        modifier = modifier.fillMaxSize()
    )
}
