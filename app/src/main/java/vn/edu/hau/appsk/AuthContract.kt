package vn.edu.hau.appsk

data class RegisterPayload(
    val fullName: String,
    val email: String,
    val password: String
)

sealed class AuthResult {
    data object Loading : AuthResult()
    data class Success(val userId: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

interface AuthRepository {
    suspend fun register(payload: RegisterPayload): AuthResult
}