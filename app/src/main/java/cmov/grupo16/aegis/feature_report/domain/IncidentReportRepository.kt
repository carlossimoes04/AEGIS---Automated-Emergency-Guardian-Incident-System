package cmov.grupo16.aegis.feature_report.domain

import cmov.grupo16.aegis.feature_report.data.model.IncidentReport

interface IncidentReportRepository {

    suspend fun saveIncidentReport(
        report: IncidentReport
    ): Result<String>
}