package com.kevin.icc.ui.navette.passenger

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.GeoPoint

/**
 * High-fidelity visualization of the shuttle route. Uses a polished schematic "Transit Board" 
 * view to provide a branded, clear and beautiful rendering of the bus position relative 
 * to the church and the station.
 */
@Composable
expect fun RealShuttleMap(
    church: GeoPoint,
    station: GeoPoint,
    bus: BusPosition?,
    modifier: Modifier
)
