package cmov.grupo16.aegis.feature_auth.domain

import cmov.grupo16.aegis.feature_auth.data.model.UserProfile

interface UserRepository {

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit>

    suspend fun getUserProfile(uid: String): Result<UserProfile?>
}