package com.marthinek.marthassh.data

enum class AuthMethod {
    PASSWORD,
    PRIVATE_KEY
}

data class ServerProfile(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authMethod: AuthMethod = AuthMethod.PASSWORD
)

/**
 * Credentials are kept separately from the visible server profile and are encrypted at rest.
 */
data class ServerCredential(
    val password: String? = null,
    val privateKey: String? = null,
    val privateKeyPassphrase: String? = null
)
