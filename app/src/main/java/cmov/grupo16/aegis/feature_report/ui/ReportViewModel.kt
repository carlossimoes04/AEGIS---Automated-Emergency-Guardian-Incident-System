package cmov.grupo16.aegis.feature_report.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cmov.grupo16.aegis.feature_auth.domain.AuthRepository
import cmov.grupo16.aegis.feature_report.data.model.IncidentReport
import cmov.grupo16.aegis.feature_report.domain.IncidentReportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModelProvider
import cmov.grupo16.aegis.di.AppContainer

data class ReportUiState(
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null
)

class ReportViewModel(
    private val incidentReportRepository: IncidentReportRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportUiState())
    val uiState = _uiState.asStateFlow()

    fun submitReport(
        incidentType: String,
        description: String,
        latitude: Double?,
        longitude: Double?,
        imageUrl: String? = null
    ) {
        viewModelScope.launch {

            val user = authRepository.getCurrentUser()

            if (user == null) {
                _uiState.value = ReportUiState(
                    errorMessage = "User is not authenticated."
                )
                return@launch
            }

            _uiState.value = ReportUiState(isLoading = true)

            val report = IncidentReport(
                uid = user.uid,
                incidentType = incidentType,
                description = description,
                latitude = latitude,
                longitude = longitude,
                timestamp = System.currentTimeMillis(),
                imageUrl = imageUrl
            )

            val result = incidentReportRepository.saveIncidentReport(report)

            result.fold(
                onSuccess = {
                    _uiState.value = ReportUiState(isSuccess = true)
                },
                onFailure = { error ->
                    _uiState.value = ReportUiState(
                        errorMessage = error.localizedMessage
                            ?: "Failed to submit incident report."
                    )
                }
            )
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {

                override fun <T : ViewModel> create(
                    modelClass: Class<T>
                ): T {
                    if (modelClass.isAssignableFrom(ReportViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return ReportViewModel(
                            incidentReportRepository = AppContainer.incidentReportRepository,
                            authRepository = AppContainer.authRepository
                        ) as T
                    }

                    throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
    }
}