package cmov.grupo16.aegis.feature_auth.data.repository

import cmov.grupo16.aegis.feature_auth.data.model.UserProfile
import cmov.grupo16.aegis.feature_auth.domain.UserRepository
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class UserRepositoryImpl(
    private val firebaseDatabase: FirebaseDatabase
) : UserRepository {

    override suspend fun saveUserProfile(
        profile: UserProfile
    ): Result<Unit> {

        return suspendCancellableCoroutine { continuation ->

            firebaseDatabase.reference
                .child("users")
                .child(profile.uid)
                .setValue(profile)
                .addOnCompleteListener { task ->

                    if (!continuation.isActive) return@addOnCompleteListener

                    if (task.isSuccessful) {
                        continuation.resume(Result.success(Unit))
                    } else {
                        continuation.resume(
                            Result.failure(
                                task.exception
                                    ?: Exception("Failed to save user profile.")
                            )
                        )
                    }
                }
        }
    }

    override suspend fun getUserProfile(
        uid: String
    ): Result<UserProfile?> {

        return suspendCancellableCoroutine { continuation ->

            firebaseDatabase.reference
                .child("users")
                .child(uid)
                .get()
                .addOnCompleteListener { task ->

                    if (!continuation.isActive) return@addOnCompleteListener

                    if (task.isSuccessful) {
                        val profile = task.result
                            ?.getValue(UserProfile::class.java)

                        continuation.resume(Result.success(profile))
                    } else {
                        continuation.resume(
                            Result.failure(
                                task.exception
                                    ?: Exception("Failed to retrieve user profile.")
                            )
                        )
                    }
                }
        }
    }
}