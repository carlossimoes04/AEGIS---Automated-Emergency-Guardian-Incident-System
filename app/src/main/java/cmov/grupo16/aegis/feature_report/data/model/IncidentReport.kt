package cmov.grupo16.aegis.feature_report.data.model

data class IncidentReport(
    val uid: String = "",
    val incidentType: String = "",
    val description: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timestamp: Long = 0L,
    val imageUrl: String? = null
)