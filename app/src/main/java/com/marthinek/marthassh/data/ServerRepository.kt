package com.marthinek.marthassh.data

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import com.marthinek.marthassh.security.SecureStorage

class ServerRepository(context: Context) {
    private val profiles = context.getSharedPreferences("marthassh_servers", Context.MODE_PRIVATE)
    private val trustedHosts = context.getSharedPreferences("marthassh_trusted_hosts", Context.MODE_PRIVATE)
    private val secureStorage = SecureStorage(context.applicationContext)

    fun loadServers(): List<ServerProfile> {
        val json = profiles.getString(PROFILES_KEY, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        ServerProfile(
                            id = item.getString("id"),
                            name = item.getString("name"),
                            host = item.getString("host"),
                            port = item.optInt("port", 22),
                            username = item.getString("username"),
                            authMethod = runCatching {
                                AuthMethod.valueOf(item.optString("authMethod", AuthMethod.PASSWORD.name))
                            }.getOrDefault(AuthMethod.PASSWORD)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveServer(profile: ServerProfile, credential: ServerCredential) {
        saveSecret(secretName(profile.id, "password"), credential.password)
        saveSecret(secretName(profile.id, "private_key"), credential.privateKey)
        saveSecret(secretName(profile.id, "private_key_passphrase"), credential.privateKeyPassphrase)
        writeProfiles(loadServers().filterNot { it.id == profile.id } + profile)
    }

    fun updateServer(profile: ServerProfile, credential: ServerCredential?, authChanged: Boolean) {
        if (authChanged) {
            removeSecretSet(profile.id)
        }
        if (credential != null) {
            when (profile.authMethod) {
                AuthMethod.PASSWORD -> {
                    saveSecret(secretName(profile.id, "password"), credential.password)
                }
                AuthMethod.PRIVATE_KEY -> {
                    saveSecret(secretName(profile.id, "private_key"), credential.privateKey)
                    saveSecret(secretName(profile.id, "private_key_passphrase"), credential.privateKeyPassphrase)
                }
            }
        }
        writeProfiles(loadServers().filterNot { it.id == profile.id } + profile)
    }

    fun loadCredential(profileId: String): ServerCredential? {
        val password = secureStorage.getString(secretName(profileId, "password"))
        val privateKey = secureStorage.getString(secretName(profileId, "private_key"))
        val passphrase = secureStorage.getString(secretName(profileId, "private_key_passphrase"))
        return if (password == null && privateKey == null) null else {
            ServerCredential(password, privateKey, passphrase)
        }
    }

    fun getTrustedFingerprint(profile: ServerProfile): String? =
        trustedHosts.getString(hostKey(profile.host, profile.port), null)

    fun saveTrustedFingerprint(profile: ServerProfile, fingerprint: String) {
        trustedHosts.edit().putString(hostKey(profile.host, profile.port), fingerprint).apply()
    }

    fun removeServer(profile: ServerProfile) {
        writeProfiles(loadServers().filterNot { it.id == profile.id })
        removeSecretSet(profile.id)
    }

    private fun removeSecretSet(profileId: String) {
        secureStorage.remove(secretName(profileId, "password"))
        secureStorage.remove(secretName(profileId, "private_key"))
        secureStorage.remove(secretName(profileId, "private_key_passphrase"))
    }

    private fun writeProfiles(servers: List<ServerProfile>) {
        val array = JSONArray()
        servers.forEach { server ->
            array.put(
                JSONObject()
                    .put("id", server.id)
                    .put("name", server.name)
                    .put("host", server.host)
                    .put("port", server.port)
                    .put("username", server.username)
                    .put("authMethod", server.authMethod.name)
            )
        }
        profiles.edit().putString(PROFILES_KEY, array.toString()).apply()
    }

    private fun saveSecret(name: String, value: String?) {
        if (value.isNullOrEmpty()) secureStorage.remove(name) else secureStorage.putString(name, value)
    }

    private fun secretName(profileId: String, kind: String): String =
        "profile_" + profileId + "_" + kind

    private fun hostKey(host: String, port: Int): String {
        val raw = (host.lowercase() + ":" + port).toByteArray(Charsets.UTF_8)
        return "host_" + Base64.encodeToString(raw, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private companion object {
        const val PROFILES_KEY = "saved_profiles"
    }
}
