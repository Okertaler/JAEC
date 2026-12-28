package com.mailchat.network.eas

import com.mailchat.data.model.EmailAccount
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Creates EAS clients for persisted Exchange ActiveSync accounts. */
@Singleton
class EasService @Inject constructor() {

    fun createClient(account: EmailAccount, password: String): EasClient {
        require(account.isEas()) { "Not an Exchange ActiveSync account" }
        val endpoint = account.easEndpoint.ifBlank { account.imapHost }
        require(endpoint.isNotBlank()) { "EAS endpoint is missing" }
        val login = if (account.easDomain.isNotBlank() && !account.username.contains('\\')) {
            "${account.easDomain}\\${account.username}"
        } else {
            account.username
        }
        // A stable ID is important for EAS provisioning and Ping across service restarts.
        val deviceId = "JAEC-" + UUID.nameUUIDFromBytes(
            "${account.emailAddress.lowercase()}|$endpoint".toByteArray(Charsets.UTF_8)
        ).toString().replace("-", "")
        val transport = HttpEasTransport(
            endpoint = endpoint,
            username = login,
            password = password,
            deviceId = deviceId,
            deviceType = "JAEC"
        )
        return EasClient(transport, account.emailAddress)
    }
}
