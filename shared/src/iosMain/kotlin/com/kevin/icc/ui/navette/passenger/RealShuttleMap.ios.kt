package com.kevin.icc.ui.navette.passenger

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.GeoPoint

// TODO(ios): integrate MapLibre Native for iOS. For now reuse the schematic map.
@Composable
actual fun RealShuttleMap(
    church: GeoPoint,
    station: GeoPoint,
    bus: BusPosition?,
    modifier: Modifier
) {
    SchematicShuttleMap(church, station, bus, modifier)
}
