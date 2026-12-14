package org.example.mirrorchyan_ops.data.auth

data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
)

data class UserProfile(
    val username: String? = null,
    val displayName: String? = null,
    val roles: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
) {
    val hasKnownPermissions: Boolean get() = permissions.isNotEmpty()

    fun canRecover(): Boolean =
        !hasKnownPermissions || permissions.contains(PERMISSION_RECOVER)
}

interface TokenStore {
    fun loadTokens(): AuthTokens?
    fun saveTokens(tokens: AuthTokens)
    fun loadProfile(): UserProfile?
    fun saveProfile(profile: UserProfile)
    fun clear()
}

const val PERMISSION_RECOVER = "cdk:recover"
const val PERMISSION_READ_LOGS = "cdk:download_log:read"
