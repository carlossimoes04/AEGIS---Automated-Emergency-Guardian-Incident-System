package cmov.grupo16.aegis.feature_map.ui

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cmov.grupo16.aegis.di.AppContainer
import cmov.grupo16.aegis.feature_auth.domain.AuthRepository
import cmov.grupo16.aegis.feature_map.data.sensor.AccelerometerDetector
import cmov.grupo16.aegis.feature_report.data.model.IncidentReport
import cmov.grupo16.aegis.feature_report.domain.IncidentReportRepository
import cmov.grupo16.aegis.feature_map.data.incidents.FirebaseIncidentFeedRepository
import cmov.grupo16.aegis.feature_map.data.location.LocationClientImpl
import cmov.grupo16.aegis.feature_map.domain.incidents.IncidentFeedRepository
import cmov.grupo16.aegis.feature_map.domain.incidents.IncidentStatus
import cmov.grupo16.aegis.feature_map.domain.incidents.MapIncident
import cmov.grupo16.aegis.feature_map.domain.location.LocationClient
import cmov.grupo16.aegis.feature_map.ui.components.DANGER_ZONE_RADIUS_METERS
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * MapViewModel (camada UI - lógica do ecrã do mapa)
 *
 * Guarda o ESTADO do ecrã (permissão, posição, erros, incidentes).
 * O ecrã (MapScreen) só desenha o que está no estado; quando o utilizador
 * faz algo, o ecrã avisa o ViewModel, que atualiza o estado, e o ecrã
 * redesenha-se sozinho.
 *
 * O ViewModel sobrevive a rotações do ecrã: se rodares o telemóvel, não
 * se perde a posição nem se volta a pedir a permissão.
 */

/**
 * Posição do utilizador. Classe nossa (em vez de android.location.Location)
 * para o ecrã não depender de classes do Android nem do Mapbox.
 */
data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float // margem de erro do GPS em metros (ex.: ±12 m)
)

/**
 * Tudo o que o ecrã precisa de saber para se desenhar.
 * É imutável: para mudar, cria-se uma cópia com .copy(...)
 */
data class MapUiState(
    val hasLocationPermission: Boolean = false, // o utilizador deu permissão?
    val permissionDenied: Boolean = false, // recusou? -> mostrar aviso
    val userLocation: UserLocation? = null, // null = GPS ainda à procura
    val errorMessage: String? = null, // null = sem erros

    // incidentes (marcadores + zonas de perigo)
    val incidents: List<MapIncident> = emptyList(), // reportes vindos do Firebase
    val selectedIncident: MapIncident? = null, // != null -> abre o bottom sheet

    // alerta do acelerómetro
    val showSafetyCheck: Boolean = false, // true -> mostra "Are you OK?"

    // pergunta "O perigo ainda existe?"
    val incidentToConfirm: MapIncident? = null, // != null -> mostra a pergunta

    val impactDetectionEnabled: Boolean = true,
    val proximityCheckEnabled: Boolean = true
)

class MapViewModel(
    private val locationClient: LocationClient,
    private val incidentFeedRepository: IncidentFeedRepository,
    private val accelerometer: AccelerometerDetector,
    private val incidentReportRepository: IncidentReportRepository, // do Membro 3
    private val authRepository: AuthRepository                      // do login
) : ViewModel() {

    // _uiState é privado e mutável (só o ViewModel altera).
    // uiState é público e só de leitura (o ecrã observa).
    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    // As "tarefas" que estão a ouvir o GPS e o Firebase (para as poder cancelar)
    private var locationJob: Job? = null
    private var incidentsJob: Job? = null

    // Incidentes sobre os quais já perguntámos (para não perguntar 2 vezes)
    private val askedIncidentIds = mutableSetOf<String>()

    // O acelerómetro arranca quando o ViewModel é criado
    // Este ViewModel é criado no AegisNavGraph e vive enquanto a app
    // estiver aberta -> o sensor fica ativo em todos os ecrãs
    init {
        accelerometer.start()

        viewModelScope.launch {
            // detetar um movimento brusco
            accelerometer.strongMovements.collect {
                // mostrar o alerta "Are you OK?" (só com login feito,
                // porque sem login não é possível gravar o report)
                if (authRepository.getCurrentUser() != null && _uiState.value.impactDetectionEnabled) {
                    _uiState.update { it.copy(showSafetyCheck = true) }
                }
            }
        }

        // Verifica periodicamente se algum incidente no mapa já expirou
        viewModelScope.launch {
            while (isActive) {
                delay(EXPIRATION_CHECK_INTERVAL_MS)
                cleanupExpiredIncidents()
            }
        }
    }

    /** Chamado quando o ViewModel é destruído (app fechada): desligar o sensor. */
    override fun onCleared() {
        accelerometer.stop()
    }

    // GPS

    /** Chamado pelo ecrã depois de o utilizador responder ao pedido de permissão. */
    fun onPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(hasLocationPermission = granted, permissionDenied = !granted)
        }
        if (granted) startLocationUpdates()
    }

    /** Começa a ouvir o GPS e atualiza o estado a cada posição nova. */
    private fun startLocationUpdates() {
        // Não começar duas vezes
        if (locationJob?.isActive == true) return

        // viewModelScope: cancelado automaticamente quando o ViewModel é
        // destruído (sair da app) -> o GPS para sozinho.
        locationJob = viewModelScope.launch {
            locationClient.getLocationUpdates(intervalMs = LOCATION_INTERVAL_MS)
                // Erro (sem permissão, GPS desligado...) -> guardar a mensagem
                .catch { e ->
                    _uiState.update { it.copy(errorMessage = e.message ?: "Erro no GPS") }
                }
                // Cada posição nova -> atualizar o estado
                .collect { location ->
                    _uiState.update {
                        it.copy(
                            userLocation = UserLocation(
                                latitude = location.latitude,
                                longitude = location.longitude,
                                accuracyMeters = location.accuracy
                            ),
                            errorMessage = null
                        )
                    }
                    // A posição mudou: estou perto de alguma zona de perigo?
                    checkNearbyIncidents()
                }
        }
    }

    /** Botão "Tentar de novo" (ex.: depois de ligar a localização). */
    fun retryLocation() {
        locationJob?.cancel()
        locationJob = null
        _uiState.update { it.copy(errorMessage = null) }
        if (_uiState.value.hasLocationPermission) startLocationUpdates()
    }

    /** Esconde a mensagem de erro. */
    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // =====================================================================
    // NOVO: INCIDENTES EM TEMPO REAL (Firebase)
    // =====================================================================

    /**
     * Começa a ouvir os reportes no Firebase (igual ao GPS: .catch + .collect).
     * É chamado pelo MapScreen quando aparece, porque o ViewModel é criado
     * antes do login e o Firebase pode recusar leituras sem login.
     */
    fun startObservingIncidents() {
        // Já está a ouvir? Não fazer nada.
        if (incidentsJob?.isActive == true) return

        incidentsJob = viewModelScope.launch {
            incidentFeedRepository.observeIncidents()
                .catch { e ->
                    _uiState.update { it.copy(errorMessage = "Erro ao carregar incidentes: ${e.message}") }
                }
                .collect { incidents ->
                    _uiState.update { it.copy(incidents = incidents) }
                    // Há incidentes novos: algum está perto de mim?
                    checkNearbyIncidents()
                }
        }
    }

    /** O utilizador tocou num marcador -> abrir o detalhe desse incidente. */
    fun onIncidentSelected(incident: MapIncident) {
        _uiState.update { it.copy(selectedIncident = incident) }
    }

    /** O utilizador fechou o painel de detalhe. */
    fun onIncidentDismissed() {
        _uiState.update { it.copy(selectedIncident = null) }
    }

    // =====================================================================
    // NOVO: respostas ao alerta "Are you OK?"
    // =====================================================================

    /** O utilizador carregou em "I'M OK": só fechamos o alerta. */
    fun onUserSafe() {
        _uiState.update { it.copy(showSafetyCheck = false) }
    }

    /**
     * O utilizador carregou em "I NEED HELP", ou não respondeu a tempo.
     * Gravamos AUTOMATICAMENTE um reporte de emergência no Firebase, na
     * posição GPS atual, usando o repositório do Membro 3. Como o mapa já
     * lê os reportes em tempo real, o alerta aparece no mapa de todos.
     */
    fun onUserNeedsHelp() {
        _uiState.update { it.copy(showSafetyCheck = false) }

        val location = _uiState.value.userLocation
        val user = authRepository.getCurrentUser()

        // Sem GPS ou sem login não conseguimos gravar o reporte
        if (location == null || user == null) {
            _uiState.update {
                it.copy(errorMessage = "Não foi possível enviar o alerta: sem GPS ou sem login.")
            }
            return
        }

        val report = IncidentReport(
            uid = user.uid,
            incidentType = "EMERGENCY ALERT",
            description = "Automatic report: sudden movement detected by the accelerometer.",
            latitude = location.latitude,
            longitude = location.longitude,
            timestamp = System.currentTimeMillis()
        )

        viewModelScope.launch {
            val result = incidentReportRepository.saveIncidentReport(report)
            if (result.isFailure) {
                _uiState.update { it.copy(errorMessage = "Erro ao enviar o alerta de emergência.") }
            }
        }
    }

    // "O perigo ainda existe?" (confirmação da comunidade)

    /**
     * Procura um incidente PERTO do utilizador (menos de 200 m) sobre o qual
     * ainda valha a pena perguntar. Se encontrar, mostra a pergunta.
     * É chamada sempre que a posição ou a lista de incidentes muda.
     */
    private fun checkNearbyIncidents() {
        val state = _uiState.value
        if (!state.proximityCheckEnabled) return
        val user = state.userLocation ?: return

        // Já está um alerta no ecrã? Não mostrar outro por cima.
        if (state.incidentToConfirm != null || state.showSafetyCheck) return

        val now = System.currentTimeMillis()

        // Primeiro incidente que cumpre TODAS as condições
        val nearby = state.incidents.firstOrNull { incident ->
            incident.status != IncidentStatus.RESOLVED &&        // ainda não resolvido
                    incident.id !in askedIncidentIds &&              // ainda não perguntámos
                    now - incident.timestamp > ONE_MINUTE_MS &&      // não acabou de ser reportado
                    distanceInMeters(user, incident) < NEARBY_DISTANCE_METERS // está perto
        } ?: return

        askedIncidentIds.add(nearby.id)
        _uiState.update { it.copy(incidentToConfirm = nearby) }
    }

    /**
     * O utilizador respondeu à pergunta: gravar o novo estado no Firebase.
     * @param status IncidentStatus.RESOLVED, IN_PROGRESS ou ACTIVE
     */
    fun onIncidentStatusAnswered(status: String) {
        val incident = _uiState.value.incidentToConfirm ?: return
        incidentFeedRepository.updateStatus(incident.id, status) { error ->
            // A gravação falhou: mostrar o erro no mapa
            _uiState.update { it.copy(errorMessage = "Não foi possível atualizar o estado: $error") }
        }
        _uiState.update { it.copy(incidentToConfirm = null) }
    }

    /** Marca o incidente ativo mais próximo do utilizador como RESOLVED (usado por comando de voz). */
    fun markNearestIncidentResolved() {
        val state = _uiState.value
        val user = state.userLocation ?: return
        val nearest = state.incidents
            .filter { it.status != IncidentStatus.RESOLVED }
            .minByOrNull { distanceInMeters(user, it) }
            ?: return

        incidentFeedRepository.updateStatus(nearest.id, IncidentStatus.RESOLVED) { error ->
            _uiState.update { it.copy(errorMessage = "Não foi possível atualizar o estado: $error") }
        }
    }

    /** O utilizador fechou a pergunta sem responder ("Não sei"). */
    fun onIncidentConfirmDismissed() {
        _uiState.update { it.copy(incidentToConfirm = null) }
    }

    private fun cleanupExpiredIncidents() {
        val state = _uiState.value
        if (state.incidents.isEmpty()) return

        val now = System.currentTimeMillis()
        val expiredIds = state.incidents
            .filter { FirebaseIncidentFeedRepository.isExpired(it.status, it.lastUpdated, now) }
            .map { it.id }

        if (expiredIds.isEmpty()) return

        // Apaga do Firebase (o listener remove-os logo do mapa para todos os utilizadores)
        expiredIds.forEach { id ->
            incidentFeedRepository.deleteIncident(id)
        }

        // Fecha o BottomSheet ou diálogo se pertenciam a um incidente acabado de expirar
        _uiState.update { current ->
            current.copy(
                selectedIncident = current.selectedIncident?.takeUnless { it.id in expiredIds },
                incidentToConfirm = current.incidentToConfirm?.takeUnless { it.id in expiredIds }
            )
        }
    }

    fun setImpactDetectionEnabled(enabled: Boolean) {
        _uiState.update { it.copy(impactDetectionEnabled = enabled) }
        if (enabled) accelerometer.start() else accelerometer.stop()
    }

    fun setProximityCheckEnabled(enabled: Boolean) {
        _uiState.update { it.copy(proximityCheckEnabled = enabled) }
    }

    companion object {
        // Distância a partir da qual consideramos que o utilizador está "perto"
        // A pergunta aparece assim que se entra no círculo
        // (+20 m de margem, porque o GPS tem sempre algum erro)
        private val NEARBY_DISTANCE_METERS = DANGER_ZONE_RADIUS_METERS.toFloat() + 20f
        // Não perguntar sobre reportes com menos de 1 minuto (ex.: o que acabaste de fazer)
        private const val ONE_MINUTE_MS = 60_000L

        // De quanto em quanto tempo pedimos uma posição nova
        private const val LOCATION_INTERVAL_MS = 5_000L // 5 segundos

        private const val EXPIRATION_CHECK_INTERVAL_MS = 30_000L // verifica a cada 30 segundos

        /**
         * Factory: ensina o Android a CRIAR este ViewModel, porque precisa
         * de receber o LocationClient (que precisa do Context da app) e o
         * repositório dos incidentes (que usa a base de dados do AppContainer).
         */
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                MapViewModel(
                    locationClient = LocationClientImpl(app.applicationContext),
                    incidentFeedRepository = FirebaseIncidentFeedRepository(AppContainer.firebaseDatabase),
                    accelerometer = AccelerometerDetector(app.applicationContext),
                    incidentReportRepository = AppContainer.incidentReportRepository,
                    authRepository = AppContainer.authRepository
                )
            }
        }
    }
}

/**
 * Distância real (em metros) entre o utilizador e um incidente.
 * O Android faz o cálculo e guarda o resultado em result[0].
 * (Também é usada pelo painel de detalhe.)
 */
fun distanceInMeters(user: UserLocation, incident: MapIncident): Float {
    val result = FloatArray(1)
    Location.distanceBetween(
        user.latitude, user.longitude,
        incident.latitude, incident.longitude,
        result
    )
    return result[0]
}