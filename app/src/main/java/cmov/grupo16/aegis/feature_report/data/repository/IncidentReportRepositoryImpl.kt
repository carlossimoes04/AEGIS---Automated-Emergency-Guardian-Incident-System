package cmov.grupo16.aegis.feature_report.data.repository

import cmov.grupo16.aegis.feature_report.data.model.IncidentReport
import cmov.grupo16.aegis.feature_report.domain.IncidentReportRepository
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class IncidentReportRepositoryImpl(
    private val firebaseDatabase: FirebaseDatabase
) : IncidentReportRepository {

    override suspend fun saveIncidentReport(
        report: IncidentReport
    ): Result<String> {

        return suspendCancellableCoroutine { continuation ->

            val reportReference = firebaseDatabase.reference
                .child("reports")
                .push()

            reportReference
                .setValue(report)
                .addOnCompleteListener { task ->

                    if (!continuation.isActive) {
                        return@addOnCompleteListener
                    }

                    if (task.isSuccessful) {
                        continuation.resume(
                            Result.success(reportReference.key!!)
                        )
                    } else {
                        continuation.resume(
                            Result.failure(
                                task.exception
                                    ?: Exception("Failed to save incident report.")
                            )
                        )
                    }
                }
        }
    }
}