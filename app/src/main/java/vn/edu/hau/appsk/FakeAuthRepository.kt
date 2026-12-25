package vn.edu.hau.appsk

import kotlinx.coroutines.delay

class FakeAuthRepository : AuthRepository {
    override suspend fun register(payload: RegisterPayload): AuthResult {
        delay(500)
        return AuthResult.Success(userId = "local_${payload.email.hashCode()}")
    }
}