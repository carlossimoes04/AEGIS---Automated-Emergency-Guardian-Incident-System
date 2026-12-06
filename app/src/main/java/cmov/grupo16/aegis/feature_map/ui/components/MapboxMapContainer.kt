package cmov.grupo16.aegis.feature_map.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import cmov.grupo16.aegis.BuildConfig
import cmov.grupo16.aegis.feature_map.domain.incidents.MapIncident
import com.mapbox.common.MapboxOptions
import com.mapbox.geojson.Point
import com.mapbox.maps.Style
import com.mapbox.maps.extension.compose.MapEffect
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.MapViewportState
import com.mapbox.maps.extension.compose.annotation.generated.CircleAnnotationGroup
import com.mapbox.maps.extension.style.layers.properties.generated.CirclePitchAlignment
import com.mapbox.maps.extension.style.layers.properties.generated.CirclePitchScale
import com.mapbox.maps.plugin.annotation.generated.CircleAnnotationOptions
import com.mapbox.maps.extension.compose.style.MapStyle
import com.mapbox.maps.plugin.PuckBearing
import com.mapbox.maps.plugin.locationcomponent.createDefault2DPuck
import com.mapbox.maps.plugin.locationcomponent.location
import kotlin.math.cos
import kotlin.math.pow

/**
 * MapboxMapContainer (componente de UI)
 *
 * Desenha o mapa do Mapbox dentro do Jetpack Compose:
 *  - estilo escuro "Mapbox Dark" (guia visual)
 *  - o ponto azul a pulsar na posição do utilizador
 *  - NOVO: para cada incidente, uma ZONA DE PERIGO (círculo translúcido com
 *    300 m reais de raio: aumenta e diminui com o zoom do mapa)
 *    que se pode tocar para ver os detalhes
 *
 * @param mapViewportState controla a "câmara" do mapa (centro, zoom, seguir)
 * @param showUserLocation true -> mostra o ponto do utilizador (só com permissão)
 * @param incidents        incidentes a desenhar
 * @param onIncidentClick  o que fazer quando se toca na zona de um incidente
 */
@Composable
fun MapboxMapContainer(
    mapViewportState: MapViewportState,
    showUserLocation: Boolean,
    modifier: Modifier = Modifier,
    incidents: List<MapIncident> = emptyList(),
    onIncidentClick: (MapIncident) -> Unit = {}
) {
    // Token público do Mapbox (local.properties -> BuildConfig). Corre uma vez.
    remember {
        MapboxOptions.accessToken = BuildConfig.MAPBOX_ACCESS_TOKEN
        true
    }

    MapboxMap(
        modifier = modifier,
        mapViewportState = mapViewportState,
        style = { MapStyle(style = Style.DARK) }
    ) {
        // ---- Ponto do utilizador (igual ao que já tinhas) ----
        MapEffect(showUserLocation) { mapView ->
            mapView.location.updateSettings {
                enabled = showUserLocation
                if (showUserLocation) {
                    locationPuck = createDefault2DPuck(withBearing = true)
                    puckBearing = PuckBearing.COURSE
                    puckBearingEnabled = true
                    pulsingEnabled = true
                }
            }
        }

        // ---- NOVO: as zonas de perigo (uma por incidente) ----

        // Zoom atual do mapa (muda quando o utilizador aproxima/afasta).
        // Como é "estado" do Compose, os círculos são recalculados sozinhos.
        val zoom = mapViewportState.cameraState?.zoom ?: 12.0

        // Usamos um GRUPO de círculos (uma só camada no mapa), porque só o grupo
        // permite "deitar" os círculos no chão quando o mapa é inclinado.
        // Quando a lista `incidents` muda (Firebase), o grupo é redesenhado sozinho.
        CircleAnnotationGroup(
            // 1) Um círculo translúcido por incidente, com 300 m reais de raio
            annotations = incidents.map { incident ->
                val color = incidentColor(incident).toArgb()
                CircleAnnotationOptions()
                    .withPoint(Point.fromLngLat(incident.longitude, incident.latitude))
                    .withCircleRadius(metersToPixels(DANGER_ZONE_RADIUS_METERS, incident.latitude, zoom))
                    .withCircleColor(color)
                    .withCircleOpacity(0.3)
                    .withCircleStrokeColor(color)
                    .withCircleStrokeWidth(2.0)
            },
            // 2) Ao tocar num círculo, descobrimos de que incidente é pelas coordenadas
            onClick = { clicked ->
                val incident = incidents.find {
                    it.latitude == clicked.point.latitude() &&
                            it.longitude == clicked.point.longitude()
                }
                if (incident != null) onIncidentClick(incident)
                true // true = o toque foi tratado aqui
            }
        ) {
            // 3) Os círculos ficam "deitados" no mapa quando ele é inclinado (3D),
            //    em vez de ficarem sempre virados para o ecrã
            circlePitchAlignment = CirclePitchAlignment.MAP
            circlePitchScale = CirclePitchScale.MAP
        }
    }
}

/** Raio da zona de perigo à volta de cada incidente, em metros reais. */
const val DANGER_ZONE_RADIUS_METERS = 100.0

/**
 * Converte METROS em PIXÉIS do ecrã, para o zoom atual do mapa.
 *
 * O Mapbox desenha os círculos em pixéis. Para a zona ter sempre 300 m
 * reais, calculamos quantos metros "cabem" num pixel neste zoom:
 *   - no zoom 0, um pixel vale ~78 271 m (no equador)
 *   - cada nível de zoom a mais divide esse valor por 2
 *   - longe do equador o mapa "estica", por isso multiplicamos por cos(latitude)
 */
private fun metersToPixels(meters: Double, latitude: Double, zoom: Double): Double {
    val metersPerPixel = 78_271.517 * cos(Math.toRadians(latitude)) / 2.0.pow(zoom)
    return meters / metersPerPixel
}