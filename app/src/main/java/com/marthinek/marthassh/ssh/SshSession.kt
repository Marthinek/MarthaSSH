package com.marthinek.marthassh.ssh

import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import net.schmizz.sshj.userauth.password.PasswordUtils
import com.marthinek.marthassh.data.AuthMethod
import com.marthinek.marthassh.data.ServerCredential
import com.marthinek.marthassh.data.ServerProfile
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.PublicKey
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

sealed interface SshConnectResult {
    data object Connected : SshConnectResult
    data class HostKeyConfirmationRequired(
        val fingerprint: String,
        val previouslyTrustedFingerprint: String?
    ) : SshConnectResult
    data class Failed(val message: String) : SshConnectResult
}

/**
 * Owns one SSH connection and one interactive PTY shell.
 * All network work should be invoked from a background dispatcher/thread.
 */
class SshSession {
    @Volatile private var client: SSHClient? = null
    @Volatile private var shell: Session.Shell? = null
    private val closed = AtomicBoolean(true)
    private val writeLock = Any()

    fun connect(
        profile: ServerProfile,
        credential: ServerCredential,
        trustedFingerprint: String?
    ): SshConnectResult {
        disconnect()

        val ssh = SSHClient()
        val observedFingerprint = AtomicReference<String?>(null)

        ssh.addHostKeyVerifier(object : HostKeyVerifier {
            override fun verify(hostname: String, port: Int, key: PublicKey): Boolean {
                val fingerprint = fingerprint(key)
                observedFingerprint.set(fingerprint)
                // Unknown or changed host keys are rejected until the user explicitly trusts them.
                return fingerprint == trustedFingerprint
            }

            override fun findExistingAlgorithms(hostname: String, port: Int): List<String> = emptyList()
        })

        try {
            ssh.connect(profile.host, profile.port)

            when (profile.authMethod) {
                AuthMethod.PASSWORD -> {
                    val password = credential.password
                        ?: return closeAndFail(ssh, "No password is saved for this server.")
                    ssh.authPassword(profile.username, password.toCharArray())
                }

                AuthMethod.PRIVATE_KEY -> {
                    val privateKey = credential.privateKey
                        ?: return closeAndFail(ssh, "No private key is saved for this server.")
                    val passphraseFinder = credential.privateKeyPassphrase
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { PasswordUtils.createOneOff(it.toCharArray()) }
                    val keyProvider = ssh.loadKeys(privateKey, null, passphraseFinder)
                    ssh.authPublickey(profile.username, keyProvider)
                }
            }

            val session = ssh.startSession()
            session.allocatePTY("xterm-256color", 100, 32, 0, 0, emptyMap())
            val activeShell = session.startShell()

            client = ssh
            shell = activeShell
            closed.set(false)
            return SshConnectResult.Connected
        } catch (error: Exception) {
            val fingerprint = observedFingerprint.get()
            runCatching { ssh.disconnect() }

            if (fingerprint != null && fingerprint != trustedFingerprint) {
                return SshConnectResult.HostKeyConfirmationRequired(
                    fingerprint = fingerprint,
                    previouslyTrustedFingerprint = trustedFingerprint
                )
            }

            return SshConnectResult.Failed(error.message ?: error.javaClass.simpleName)
        }
    }

    fun startOutputReader(onText: (String) -> Unit) {
        val activeShell = shell ?: return
        startReader(activeShell.inputStream, "MarthaSSH-stdout", onText)
        startReader(activeShell.errorStream, "MarthaSSH-stderr", onText)
    }

    fun send(text: String) {
        synchronized(writeLock) {
            val output = shell?.outputStream ?: throw IllegalStateException("SSH shell is not connected.")
            output.write(text.toByteArray(StandardCharsets.UTF_8))
            output.flush()
        }
    }

    fun disconnect() {
        closed.set(true)
        val activeShell = shell
        shell = null
        runCatching { activeShell?.close() }

        val activeClient = client
        client = null
        runCatching { activeClient?.disconnect() }
    }

    private fun startReader(input: InputStream, threadName: String, onText: (String) -> Unit) {
        Thread({
            try {
                InputStreamReader(input, StandardCharsets.UTF_8).use { reader ->
                    val buffer = CharArray(2048)
                    while (!closed.get()) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        if (count > 0) onText(String(buffer, 0, count))
                    }
                }
            } catch (error: IOException) {
                if (!closed.get()) onText("\n[SSH stream closed: " + (error.message ?: "connection ended") + "]\n")
            } catch (error: Exception) {
                if (!closed.get()) onText("\n[SSH stream error: " + (error.message ?: "unknown error") + "]\n")
            }
        }, threadName).apply {
            isDaemon = true
            start()
        }
    }

    private fun closeAndFail(ssh: SSHClient, message: String): SshConnectResult.Failed {
        runCatching { ssh.disconnect() }
        return SshConnectResult.Failed(message)
    }

    private fun fingerprint(key: PublicKey): String {
        val sshKeyBlob = Buffer.PlainBuffer().putPublicKey(key).compactData
        val digest = MessageDigest.getInstance("SHA-256").digest(sshKeyBlob)
        return "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(digest)
    }
}
