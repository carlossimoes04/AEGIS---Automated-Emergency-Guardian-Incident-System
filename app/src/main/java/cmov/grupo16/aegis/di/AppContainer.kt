package cmov.grupo16.aegis.di

import cmov.grupo16.aegis.core.network.NvidiaApiService
import cmov.grupo16.aegis.feature_auth.data.AuthRepositoryImpl
import cmov.grupo16.aegis.feature_auth.domain.AuthRepository
import cmov.grupo16.aegis.feature_scanner.data.remote.FandomApiService
import cmov.grupo16.aegis.feature_scanner.data.repository.VillainDetectionRepositoryImpl
import cmov.grupo16.aegis.feature_scanner.domain.repository.VillainDetectionRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import com.google.firebase.database.FirebaseDatabase
import cmov.grupo16.aegis.feature_auth.data.UserRepositoryImpl
import cmov.grupo16.aegis.feature_auth.domain.UserRepository
import cmov.grupo16.aegis.feature_report.data.repository.IncidentReportRepositoryImpl
import cmov.grupo16.aegis.feature_report.domain.IncidentReportRepository
import cmov.grupo16.aegis.feature_jarvis.data.repository.JarvisRepositoryImpl
import cmov.grupo16.aegis.feature_jarvis.domain.repository.JarvisRepository
import cmov.grupo16.aegis.feature_scanner.data.remote.WikipediaApiService

/**
 * Manual Dependency Injection container holding app-wide singletons.
 */
object AppContainer {

    val gson: Gson by lazy { Gson() }

    val nvidiaApiService: NvidiaApiService by lazy {
        NvidiaApiService.create()
    }

    val fandomApiService: FandomApiService by lazy {
        FandomApiService.create()
    }

    val wikipediaApiService: WikipediaApiService by lazy {
        WikipediaApiService.create()
    }

    val villainDetectionRepository: VillainDetectionRepository by lazy {
        VillainDetectionRepositoryImpl(
            nvidiaApiService = nvidiaApiService,
            fandomApiService = fandomApiService,
            wikipediaApiService = wikipediaApiService,
            gson = gson
        )
    }

    // Firebase Authentication
    val firebaseAuth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    // Firebase Realtime Database
    val firebaseDatabase: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance(
            "https://aegis---group16-default-rtdb.europe-west1.firebasedatabase.app"
        )
    }

    // Authentication Repository
    val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl(
            firebaseAuth = firebaseAuth
        )
    }

    // User Repository
    val userRepository: UserRepository by lazy {
        UserRepositoryImpl(
            firebaseDatabase = firebaseDatabase
        )
    }

    // Incident Report Repository
    val incidentReportRepository: IncidentReportRepository by lazy {
        IncidentReportRepositoryImpl(
            firebaseDatabase = firebaseDatabase
        )
    }

    // A.E.G.I.S. Voice Assistant Repository
    val jarvisRepository: JarvisRepository by lazy {
        JarvisRepositoryImpl(
            nvidiaApiService = nvidiaApiService,
            gson = gson
        )
    }
}