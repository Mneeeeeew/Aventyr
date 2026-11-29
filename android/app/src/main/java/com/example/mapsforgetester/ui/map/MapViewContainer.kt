package com.example.mapsforgetester.ui.map

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.RoadGraph
import com.example.mapsforgetester.domain.routing.RouteResult
import org.mapsforge.core.graphics.Cap
import org.mapsforge.core.graphics.Color as MapsforgeColor
import org.mapsforge.core.graphics.Join
import org.mapsforge.core.graphics.Style
import org.mapsforge.core.model.LatLong
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.overlay.Marker
import org.mapsforge.map.layer.overlay.Polyline
import org.mapsforge.map.layer.renderer.TileRendererLayer
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes
import java.io.File

/**
 * AndroidView wrapper for Mapsforge MapView in Jetpack Compose.
 * Manages MapView lifecycle, tile caching, map layers, markers, gesture detection, and route polyline rendering.
 */
@Composable
fun MapViewContainer(
    mapFile: File,
    centerPoint: GeoPoint,
    deviceLocation: GeoPoint?,
    startPoint: GeoPoint?,
    destinationPoint: GeoPoint?,
    startNode: GraphNode?,
    destinationNode: GraphNode?,
    roadGraph: RoadGraph?,
    routeResult: RouteResult?,
    zoomLevel: Byte,
    isDeviceLocationOnMap: Boolean = true,
    onMapTap: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnMapTap by rememberUpdatedState(onMapTap)

    // Pre-create marker bitmaps
    val deviceMarkerBitmap = remember { MarkerUtils.createCircleMarker(Color.BLUE, radiusPx = 20f) }
    val startMarkerBitmap = remember { MarkerUtils.createCircleMarker(Color.GREEN, radiusPx = 22f) }
    val destinationMarkerBitmap = remember { MarkerUtils.createCircleMarker(Color.RED, radiusPx = 22f) }

    val graphNodeBitmap = remember { MarkerUtils.createCircleMarker(Color.DKGRAY, radiusPx = 8f) }
    val snappedNodeBitmap = remember { MarkerUtils.createCircleMarker(Color.YELLOW, strokeColor = Color.BLACK, radiusPx = 14f) }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var hasCenteredOnLaunch by remember { mutableStateOf(false) }

    // Initial center positioning on launch or when center point changes explicitly
    LaunchedEffect(mapViewRef, centerPoint) {
        val mv = mapViewRef ?: return@LaunchedEffect
        if (!hasCenteredOnLaunch) {
            val initialLatLong = if (deviceLocation != null && isDeviceLocationOnMap) {
                LatLong(deviceLocation.latitude, deviceLocation.longitude)
            } else {
                LatLong(centerPoint.latitude, centerPoint.longitude)
            }
            mv.model.mapViewPosition.setCenter(initialLatLong)
            mv.model.mapViewPosition.zoomLevel = zoomLevel
            hasCenteredOnLaunch = true
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            MapView(context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                isClickable = true

                val tileCache = AndroidUtil.createTileCache(
                    context,
                    "mapcache",
                    model.displayModel.tileSize,
                    1.0f,
                    model.frameBufferModel.overdrawFactor,
                    false
                )

                val mapDataStore = MapFile(mapFile)

                val tileRendererLayer = TileRendererLayer(
                    tileCache,
                    mapDataStore,
                    model.mapViewPosition,
                    AndroidGraphicFactory.INSTANCE
                )
                tileRendererLayer.setXmlRenderTheme(MapsforgeThemes.DEFAULT)

                layerManager.layers.add(tileRendererLayer)

                // Single MapTapLayer to cleanly handle tap events
                val tapLayer = MapTapLayer { latLong ->
                    currentOnMapTap(GeoPoint(latLong.latitude, latLong.longitude))
                    true
                }
                layerManager.layers.add(tapLayer)

                // Initial position setup
                model.mapViewPosition.setCenter(LatLong(centerPoint.latitude, centerPoint.longitude))
                model.mapViewPosition.zoomLevel = zoomLevel
                mapViewRef = this
            }
        },
        update = { mapView ->
            synchronized(mapView.layerManager.layers) {
                val layers = mapView.layerManager.layers

                // Remove existing markers and polylines to redraw updated overlays
                val markersToRemove = layers.filterIsInstance<Marker>()
                val polylinesToRemove = layers.filterIsInstance<Polyline>()
                layers.removeAll(markersToRemove)
                layers.removeAll(polylinesToRemove)

                // Render Route Polyline if present
                routeResult?.let { route ->
                    val paint = AndroidGraphicFactory.INSTANCE.createPaint().apply {
                        color = AndroidGraphicFactory.INSTANCE.createColor(MapsforgeColor.BLUE)
                        strokeWidth = 12f
                        setStyle(Style.STROKE)
                        setStrokeCap(Cap.ROUND)
                        setStrokeJoin(Join.ROUND)
                    }
                    val polyline = Polyline(paint, AndroidGraphicFactory.INSTANCE)
                    val latLongs = polyline.latLongs
                    route.waypoints.forEach { point ->
                        latLongs.add(LatLong(point.latitude, point.longitude))
                    }
                    layers.add(polyline)
                }

                // Add road graph nodes as small dots if small graph
                if (roadGraph != null && roadGraph.nodes.size <= 500) {
                    roadGraph.nodes.values.forEach { node ->
                        val nodeMarker = Marker(
                            LatLong(node.latitude, node.longitude),
                            graphNodeBitmap,
                            -graphNodeBitmap.width / 2,
                            -graphNodeBitmap.height / 2
                        )
                        layers.add(nodeMarker)
                    }
                }

                // Add snapped start node marker
                startNode?.let { node ->
                    val snappedMarker = Marker(
                        LatLong(node.latitude, node.longitude),
                        snappedNodeBitmap,
                        -snappedNodeBitmap.width / 2,
                        -snappedNodeBitmap.height / 2
                    )
                    layers.add(snappedMarker)
                }

                // Add snapped destination node marker
                destinationNode?.let { node ->
                    val snappedMarker = Marker(
                        LatLong(node.latitude, node.longitude),
                        snappedNodeBitmap,
                        -snappedNodeBitmap.width / 2,
                        -snappedNodeBitmap.height / 2
                    )
                    layers.add(snappedMarker)
                }

                // Add device location marker if available and on map
                if (isDeviceLocationOnMap) {
                    deviceLocation?.let { loc ->
                        val deviceMarker = Marker(
                            LatLong(loc.latitude, loc.longitude),
                            deviceMarkerBitmap,
                            -deviceMarkerBitmap.width / 2,
                            -deviceMarkerBitmap.height / 2
                        )
                        layers.add(deviceMarker)
                    }
                }

                // Add start point marker
                startPoint?.let { start ->
                    val startMarker = Marker(
                        LatLong(start.latitude, start.longitude),
                        startMarkerBitmap,
                        -startMarkerBitmap.width / 2,
                        -startMarkerBitmap.height / 2
                    )
                    layers.add(startMarker)
                }

                // Add destination point marker
                destinationPoint?.let { dest ->
                    val destMarker = Marker(
                        LatLong(dest.latitude, dest.longitude),
                        destinationMarkerBitmap,
                        -destinationMarkerBitmap.width / 2,
                        -destinationMarkerBitmap.height / 2
                    )
                    layers.add(destMarker)
                }
            }

            mapView.repaint()
        }
    )

    DisposableEffect(Unit) {
        onDispose {
            mapViewRef?.destroyAll()
            mapViewRef = null
        }
    }
}
