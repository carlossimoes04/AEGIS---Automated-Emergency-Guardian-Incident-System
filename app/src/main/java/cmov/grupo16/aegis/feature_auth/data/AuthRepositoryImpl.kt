
package cmov.grupo16.aegis.feature_auth.data

import cmov.grupo16.aegis.feature_auth.domain.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.AuthResult
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AuthRepositoryImpl(
    private val firebaseAuth: FirebaseAuth
) : AuthRepository {

    override fun getCurrentUser(): FirebaseUser? {
        return firebaseAuth.currentUser
    }

    override suspend fun login(
        email: String,
        password: String
    ): Result<FirebaseUser> {
        return firebaseAuth
            .signInWithEmailAndPassword(email, password)
            .awaitFirebaseUser()
    }

    override suspend fun register(
        email: String,
        password: String
    ): Result<FirebaseUser> {
        return firebaseAuth
            .createUserWithEmailAndPassword(email, password)
            .awaitFirebaseUser()
    }

    override suspend fun logout() {
        firebaseAuth.signOut()
    }

    private suspend fun Task<AuthResult>.awaitFirebaseUser():
            Result<FirebaseUser> = suspendCancellableCoroutine { continuation ->

        addOnCompleteListener { task ->

            if (!continuation.isActive) return@addOnCompleteListener

            if (task.isSuccessful) {
                val user = task.result?.user

                if (user != null) {
                    continuation.resume(Result.success(user))
                } else {
                    continuation.resume(
                        Result.failure(
                            Exception("Firebase did not return a user.")
                        )
                    )
                }
            } else {
                continuation.resume(
                    Result.failure(
                        task.exception
                            ?: Exception("Authentication failed.")
                    )
                )
            }
        }
    }
}
