package com.kevin.icc.ui.navette.passenger

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kevin.icc.domain.model.BusPosition
import com.kevin.icc.domain.model.GeoPoint

/**
 * Real street map with the live bus. Android uses MapLibre (free tiles, no API key); iOS falls
 * back to the schematic map until a native MapLibre integration is added.
 */
@Composable
expect fun RealShuttleMap(
    church: GeoPoint,
    station: GeoPoint,
    bus: BusPosition?,
    modifier: Modifier
)
