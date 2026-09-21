package com.quickify.app.ui.map

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.quickify.app.R
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconAnchor
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

class LocationMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val mapView: MapView
    private val unavailableText: TextView

    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var location: GeoPoint? = null
    private var showPrecisionRing = false
    private var lifecycleOwner: LifecycleOwner? = null

    init {
        MapLibre.getInstance(context.applicationContext)

        setBackgroundResource(R.drawable.bg_map_placeholder)
        clipToOutline = true
        val inset = (INSET_DP * resources.displayMetrics.density).toInt()
        setPadding(inset, inset, inset, inset)

        mapView = MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).apply {
            visibility = View.GONE
        }
        addView(mapView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        unavailableText = TextView(context).apply {
            setText(R.string.map_location_unavailable)
            setTextColor(ContextCompat.getColor(context, R.color.ink_muted))
            textSize = 15f
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        addView(unavailableText, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        mapView.getMapAsync(::onMapReady)
    }

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onCreate(owner: LifecycleOwner) = mapView.onCreate(null)
        override fun onStart(owner: LifecycleOwner) = mapView.onStart()
        override fun onResume(owner: LifecycleOwner) = mapView.onResume()
        override fun onPause(owner: LifecycleOwner) = mapView.onPause()
        override fun onStop(owner: LifecycleOwner) = mapView.onStop()
        override fun onDestroy(owner: LifecycleOwner) {
            mapView.onDestroy()
            owner.lifecycle.removeObserver(this)
            lifecycleOwner = null
        }
    }

    private val memoryCallbacks = object : ComponentCallbacks2 {
        override fun onConfigurationChanged(newConfig: Configuration) = Unit
        override fun onLowMemory() = mapView.onLowMemory()
        override fun onTrimMemory(level: Int) = Unit
    }

    fun showLocation(point: GeoPoint, precisionRing: Boolean) {
        location = point
        showPrecisionRing = precisionRing
        unavailableText.visibility = View.GONE
        mapView.visibility = View.VISIBLE
        render()
    }

    fun showUnavailable() {
        location = null
        mapView.visibility = View.GONE
        unavailableText.visibility = View.VISIBLE
    }

    private fun onMapReady(map: MapLibreMap) {
        this.map = map
        map.uiSettings.apply {
            isRotateGesturesEnabled = false
            isTiltGesturesEnabled = false
        }

        val tiles = TileSet(TILE_JSON_VERSION, OSM_TILE_URL).apply {
            maxZoom = OSM_MAX_ZOOM
            attribution = OSM_ATTRIBUTION
        }
        val coral = ContextCompat.getColor(context, R.color.brand_coral)
        val pin = requireNotNull(ContextCompat.getDrawable(context, R.drawable.ic_quickify_pin))

        map.setStyle(
            Style.Builder()
                .withSource(RasterSource(TILE_SOURCE_ID, tiles, OSM_TILE_SIZE))
                .withLayer(RasterLayer(TILE_LAYER_ID, TILE_SOURCE_ID))
                .withSource(GeoJsonSource(RING_SOURCE_ID))
                .withLayer(FillLayer(RING_FILL_LAYER_ID, RING_SOURCE_ID).withProperties(
                    fillColor(coral), fillOpacity(RING_FILL_OPACITY)
                ))
                .withLayer(LineLayer(RING_LINE_LAYER_ID, RING_SOURCE_ID).withProperties(
                    lineColor(coral), lineWidth(RING_LINE_WIDTH)
                ))
                .withImage(PIN_IMAGE_ID, pin)
                .withSource(GeoJsonSource(PIN_SOURCE_ID))
                .withLayer(SymbolLayer(PIN_LAYER_ID, PIN_SOURCE_ID).withProperties(
                    iconImage(PIN_IMAGE_ID),
                    iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    iconAllowOverlap(true),
                    iconIgnorePlacement(true)
                ))
        ) { loaded ->
            style = loaded
            render()
        }
    }

    private fun render() {
        val point = location ?: return
        val loaded = style ?: return
        val map = map ?: return

        loaded.getSourceAs<GeoJsonSource>(PIN_SOURCE_ID)
            ?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(point.longitude, point.latitude)))

        val ring = if (showPrecisionRing) point.circle(GeoPoint.PRECISION_RADIUS_METERS) else emptyList()
        val ringSource = loaded.getSourceAs<GeoJsonSource>(RING_SOURCE_ID)
        if (ring.isEmpty()) {
            ringSource?.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
        } else {
            val outline = ring.map { Point.fromLngLat(it.longitude, it.latitude) }
            ringSource?.setGeoJson(Feature.fromGeometry(Polygon.fromLngLats(listOf(outline))))
        }

        mapView.doOnLayout {
            val update = if (ring.isEmpty()) {
                CameraUpdateFactory.newLatLngZoom(LatLng(point.latitude, point.longitude), PIN_ZOOM)
            } else {
                val bounds = LatLngBounds.Builder()
                    .includes(ring.map { LatLng(it.latitude, it.longitude) })
                    .build()
                CameraUpdateFactory.newLatLngBounds(bounds, (RING_PADDING_DP * resources.displayMetrics.density).toInt())
            }
            map.moveCamera(update)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lifecycleOwner = findViewTreeLifecycleOwner()?.also { it.lifecycle.addObserver(lifecycleObserver) }
        context.applicationContext.registerComponentCallbacks(memoryCallbacks)
    }

    override fun onDetachedFromWindow() {
        context.applicationContext.unregisterComponentCallbacks(memoryCallbacks)
        lifecycleOwner?.lifecycle?.removeObserver(lifecycleObserver)
        lifecycleOwner = null
        super.onDetachedFromWindow()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (mapView.visibility == View.VISIBLE) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private companion object {
        const val INSET_DP = 2
        const val RING_PADDING_DP = 24
        const val PIN_ZOOM = 15.0

        const val TILE_JSON_VERSION = "2.2.0"
        const val OSM_TILE_URL = "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        const val OSM_TILE_SIZE = 256
        const val OSM_MAX_ZOOM = 19f
        const val OSM_ATTRIBUTION = "© OpenStreetMap contributors"

        const val TILE_SOURCE_ID = "osm-tiles"
        const val TILE_LAYER_ID = "osm-tiles-layer"
        const val RING_SOURCE_ID = "precision-ring"
        const val RING_FILL_LAYER_ID = "precision-ring-fill"
        const val RING_LINE_LAYER_ID = "precision-ring-line"
        const val PIN_SOURCE_ID = "location-pin"
        const val PIN_LAYER_ID = "location-pin-layer"
        const val PIN_IMAGE_ID = "location-pin-image"

        const val RING_FILL_OPACITY = 0.18f
        const val RING_LINE_WIDTH = 2f
    }
}
