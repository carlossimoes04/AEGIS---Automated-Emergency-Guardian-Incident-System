
package cmov.grupo16.aegis.feature_auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cmov.grupo16.aegis.feature_auth.domain.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModelProvider
import cmov.grupo16.aegis.di.AppContainer
import cmov.grupo16.aegis.feature_auth.data.model.UserProfile
import cmov.grupo16.aegis.feature_auth.domain.UserRepository

data class AuthUiState(
    val currentUser: FirebaseUser? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    val isAuthenticated: Boolean
        get() = currentUser != null
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(
            currentUser = authRepository.getCurrentUser()
        )
    )

    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null
            )

            val result = authRepository.login(email, password)

            result.fold(
                onSuccess = { user ->

                    // Retrieve the user profile from Firebase
                    val profileResult = userRepository.getUserProfile(user.uid)

                    profileResult.fold(
                        onSuccess = { profile ->
                            if (profile != null) {
                                _uiState.value = AuthUiState(
                                    currentUser = user
                                )
                            } else {
                                _uiState.value = AuthUiState(
                                    currentUser = user,
                                    errorMessage = "User profile not found."
                                )
                            }
                        },
                        onFailure = { error ->
                            _uiState.value = AuthUiState(
                                currentUser = user,
                                errorMessage = "Could not retrieve user profile: ${
                                    error.localizedMessage
                                }"
                            )
                        }
                    )
                },

                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.localizedMessage ?: "Login failed."
                    )
                }
            )
        }
    }

    fun register(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null
            )

            val result = authRepository.register(email, password)

            result.fold(
                onSuccess = { user ->

                    // Create the user profile
                    val profile = UserProfile(
                        uid = user.uid,
                        email = user.email.orEmpty(),
                        createdAt = System.currentTimeMillis()
                    )

                    // Save the profile in Firebase Realtime Database
                    val profileResult = userRepository.saveUserProfile(profile)

                    _uiState.value = AuthUiState(
                        currentUser = user,
                        errorMessage = profileResult.exceptionOrNull()?.let {
                            "Account created, but profile could not be saved: ${it.localizedMessage}"
                        }
                    )
                },

                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = error.localizedMessage
                            ?: "Registration failed."
                    )
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()

            _uiState.value = AuthUiState()
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null
        )
    }

    companion object {
        val Factory: ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {

                override fun <T : ViewModel> create(
                    modelClass: Class<T>
                ): T {
                    if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return AuthViewModel(
                            authRepository = AppContainer.authRepository,
                            userRepository = AppContainer.userRepository
                        ) as T
                    }

                    throw IllegalArgumentException(
                        "Unknown ViewModel class"
                    )
                }
            }
    }
}
