package cmov.grupo16.aegis.feature_auth.domain

import com.google.firebase.auth.FirebaseUser

interface AuthRepository {

    fun getCurrentUser(): FirebaseUser?

    suspend fun login(
        email: String,
        password: String
    ): Result<FirebaseUser>

    suspend fun register(
        email: String,
        password: String
    ): Result<FirebaseUser>

    suspend fun logout()
}
