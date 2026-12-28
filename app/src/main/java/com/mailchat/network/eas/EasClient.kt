package com.mailchat.network.eas

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Transport boundary keeps protocol tests independent from Android/network code. */
interface EasTransport {
    suspend fun post(
        command: String,
        user: String,
        body: ByteArray,
        extraParams: Map<String, String> = emptyMap(),
        timeoutMs: Int = 30_000
    ): ByteArray
}

class EasProtocolException(
    val command: String,
    val status: String?,
    message: String
) : Exception(message)

class EasHttpException(
    val httpStatus: Int,
    message: String
) : Exception(message)

data class EasFolder(
    val id: String,
    val parentId: String,
    val type: Int,
    val name: String
)

data class EasSyncItem(
    val serverId: String,
    val fields: Map<String, String>
)

data class EasSyncResult(
    val syncKey: String,
    val added: List<EasSyncItem> = emptyList(),
    val changed: List<EasSyncItem> = emptyList(),
    val deleted: List<String> = emptyList(),
    val moreAvailable: Boolean = false
)

data class EasPingResult(
    val status: String,
    val changedFolderIds: List<String> = emptyList()
)

data class EasItemBody(
    val type: Int,
    val data: ByteArray?,
    val text: String? = null,
    val truncated: Boolean = false
)

data class EasAttachmentInfo(
    val fileReference: String,
    val displayName: String? = null,
    val contentType: String? = null,
    val contentId: String? = null,
    val contentLocation: String? = null,
    val isInline: Boolean = false
)

data class EasFetchedItem(
    val fields: Map<String, String> = emptyMap(),
    val bodies: List<EasItemBody> = emptyList(),
    val attachments: List<EasAttachmentInfo> = emptyList()
)

/**
 * Small EAS client for mail send/receive and direct push.
 *
 * The transport is deliberately separate: production uses HTTPS Basic Auth, while tests can
 * provide recorded WBXML responses without a server.
 */
class EasClient(
    private val transport: EasTransport,
    private val user: String
) {
    private var provisioned = false
    private var policyKey: String? = null

    private suspend fun post(
        command: String,
        request: WbxmlElement,
        extraParams: Map<String, String> = emptyMap(),
        timeoutMs: Int = 30_000
    ): ByteArray = transport.post(
        command = command,
        user = user,
        body = Wbxml.render(request),
        extraParams = buildMap {
            putAll(extraParams)
            policyKey?.let { put("PolicyKey", it) }
        },
        timeoutMs = timeoutMs
    )

    private fun parse(response: ByteArray): List<WbxmlNode> =
        if (response.isEmpty()) emptyList() else Wbxml.Reader(response).parse()

    private fun checkStatus(command: String, status: String?) {
        if (status != null && status != "1") {
            throw EasProtocolException(command, status, "$command failed with EAS status $status")
        }
    }

    private suspend fun ensureProvisioned() {
        if (provisioned) return
        val deviceInformation = wbxmlTag(
            "Settings", "DeviceInformation",
            wbxmlTag(
                "Settings", "Set",
                wbxmlTag("Settings", "Model", text = "JAEC"),
                wbxmlTag("Settings", "FriendlyName", text = "JAEC Mail"),
                wbxmlTag("Settings", "OS", text = "Android"),
                wbxmlTag("Settings", "UserAgent", text = "JAEC/3.13")
            )
        )
        val first = wbxmlTag(
            "Provision", "Provision",
            deviceInformation,
            wbxmlTag(
                "Provision", "Policies",
                wbxmlTag(
                    "Provision", "Policy",
                    wbxmlTag("Provision", "PolicyType", text = "MS-EAS-Provisioning-WBXML")
                )
            )
        )
        val firstNodes = parse(post("Provision", first))
        checkStatus("Provision", Wbxml.textOf(Wbxml.find(firstNodes, "Provision.Status")))
        val temporaryKey = Wbxml.textOf(Wbxml.find(firstNodes, "Provision.PolicyKey"))
            ?: throw EasProtocolException("Provision", null, "Provision returned no PolicyKey")

        val acknowledgement = wbxmlTag(
            "Provision", "Provision",
            wbxmlTag(
                "Provision", "Policies",
                wbxmlTag(
                    "Provision", "Policy",
                    wbxmlTag("Provision", "PolicyType", text = "MS-EAS-Provisioning-WBXML"),
                    wbxmlTag("Provision", "PolicyKey", text = temporaryKey),
                    wbxmlTag("Provision", "Status", text = "1")
                )
            )
        )
        val secondNodes = parse(
            post(
                "Provision",
                acknowledgement,
                extraParams = mapOf("PolicyKey" to temporaryKey)
            )
        )
        checkStatus("Provision", Wbxml.textOf(Wbxml.find(secondNodes, "Provision.Status")))
        policyKey = Wbxml.textOf(Wbxml.find(secondNodes, "Provision.PolicyKey")) ?: temporaryKey
        provisioned = true
    }

    suspend fun listFolders(): List<EasFolder> {
        ensureProvisioned()
        val request = wbxmlTag(
            "FolderHierarchy", "FolderSync",
            wbxmlTag("FolderHierarchy", "SyncKey", text = "0")
        )
        val nodes = parse(post("FolderSync", request))
        checkStatus("FolderSync", Wbxml.textOf(Wbxml.find(nodes, "FolderHierarchy.Status")))
        return Wbxml.findAll(nodes, "FolderHierarchy.Add").mapNotNull { add ->
            val id = Wbxml.textOf(Wbxml.find(add.children, "FolderHierarchy.ServerId"))
            val parent = Wbxml.textOf(Wbxml.find(add.children, "FolderHierarchy.ParentId"))
            val type = Wbxml.textOf(Wbxml.find(add.children, "FolderHierarchy.Type"))?.toIntOrNull()
            val name = Wbxml.textOf(Wbxml.find(add.children, "FolderHierarchy.DisplayName"))
            if (id == null || parent == null || type == null || name == null) null
            else EasFolder(id, parent, type, name)
        }
    }

    suspend fun syncFolder(
        folderId: String,
        syncKey: String = "0",
        windowSize: Int = 50
    ): EasSyncResult {
        ensureProvisioned()
        val collection = wbxmlTag(
            "AirSync", "Collection",
            wbxmlTag("AirSync", "SyncKey", text = syncKey),
            wbxmlTag("AirSync", "CollectionId", text = folderId),
            wbxmlTag("AirSync", "Class", text = "Email"),
            wbxmlTag("AirSync", "WindowSize", text = windowSize.toString())
        )
        val request = wbxmlTag(
            "AirSync", "Sync",
            wbxmlTag("AirSync", "Collections", collection)
        )
        val response = post("Sync", request)
        if (response.isEmpty()) return EasSyncResult(syncKey = syncKey)
        val nodes = parse(response)
        Wbxml.findAll(nodes, "AirSync.Status").forEach { status ->
            checkStatus("Sync", Wbxml.textOf(status))
        }
        val newKey = Wbxml.textOf(Wbxml.find(nodes, "AirSync.SyncKey")) ?: syncKey
        fun items(path: String): List<EasSyncItem> = Wbxml.findAll(nodes, path).map { item ->
            val serverId = Wbxml.textOf(Wbxml.find(item.children, "AirSync.ServerId")).orEmpty()
            val applicationData = Wbxml.find(item.children, "AirSync.ApplicationData")
            EasSyncItem(serverId, Wbxml.leaves(applicationData?.children.orEmpty()))
        }
        val deleted = Wbxml.findAll(nodes, "AirSync.Delete").mapNotNull { delete ->
            Wbxml.textOf(Wbxml.find(delete.children, "AirSync.ServerId"))
        }
        return EasSyncResult(
            syncKey = newKey,
            added = items("AirSync.Add"),
            changed = items("AirSync.Change"),
            deleted = deleted,
            moreAvailable = Wbxml.find(nodes, "AirSync.MoreAvailable") != null
        )
    }

    suspend fun fetchItem(folderId: String, itemId: String): EasFetchedItem {
        ensureProvisioned()
        val options = wbxmlTag(
            "ItemOperations", "Options",
            wbxmlTag(
                "AirSyncBase", "BodyPreference",
                wbxmlTag("AirSyncBase", "Type", text = "4")
            ),
            wbxmlTag("AirSync", "MIMESupport", text = "2")
        )
        val request = wbxmlTag(
            "ItemOperations", "ItemOperations",
            wbxmlTag(
                "ItemOperations", "Fetch",
                wbxmlTag("ItemOperations", "Store", text = "Mailbox"),
                wbxmlTag("AirSync", "CollectionId", text = folderId),
                wbxmlTag("AirSync", "ServerId", text = itemId),
                options
            )
        )
        val nodes = parse(post("ItemOperations", request))
        val root = Wbxml.find(nodes, "ItemOperations.ItemOperations")
            ?: throw EasProtocolException("ItemOperations", null, "No ItemOperations response")
        checkStatus("ItemOperations", directText(root.children, "ItemOperations.Status"))
        val response = root.children.firstOrNull { it.path == "ItemOperations.Response" }
            ?: throw EasProtocolException("ItemOperations", null, "No ItemOperations response body")
        val fetch = response.children.firstOrNull { it.path == "ItemOperations.Fetch" }
            ?: throw EasProtocolException("ItemOperations", null, "No Fetch response")
        checkStatus("ItemOperations.Fetch", directText(fetch.children, "ItemOperations.Status"))
        val properties = fetch.children.firstOrNull { it.path == "ItemOperations.Properties" }
            ?: return EasFetchedItem()
        return parseFetchedItem(properties.children)
    }

    private fun parseFetchedItem(nodes: List<WbxmlNode>): EasFetchedItem {
        val structured = setOf(
            "AirSyncBase.Attachments", "AirSyncBase.Body", "AirSyncBase.NativeBodyType",
            "AirSyncBase.ContentType"
        )
        val fields = Wbxml.leaves(nodes.filter { it.path !in structured })
        val bodies = Wbxml.findAll(nodes, "AirSyncBase.Body").map { body ->
            val type = directText(body.children, "AirSyncBase.Type")?.toIntOrNull() ?: 1
            val dataNode = body.children.firstOrNull { it.path == "AirSyncBase.Data" }
            val opaque = Wbxml.opaqueOf(dataNode)
            val text = Wbxml.textOf(dataNode)
            EasItemBody(
                type = type,
                data = opaque ?: text?.toByteArray(Charsets.UTF_8),
                text = text,
                truncated = directText(body.children, "AirSyncBase.Truncated") == "1"
            )
        }
        val attachments = Wbxml.findAll(nodes, "AirSyncBase.Attachment").mapNotNull { attachment ->
            val reference = directText(attachment.children, "AirSyncBase.FileReference")
                ?: return@mapNotNull null
            EasAttachmentInfo(
                fileReference = reference,
                displayName = directText(attachment.children, "AirSyncBase.DisplayName"),
                contentType = directText(attachment.children, "AirSyncBase.ContentType"),
                contentId = directText(attachment.children, "AirSyncBase.ContentId"),
                contentLocation = directText(attachment.children, "AirSyncBase.ContentLocation"),
                isInline = Wbxml.find(attachment.children, "AirSyncBase.IsInline") != null
            )
        }
        return EasFetchedItem(fields, bodies, attachments)
    }

    suspend fun fetchAttachment(fileReference: String): ByteArray {
        ensureProvisioned()
        val request = wbxmlTag(
            "ItemOperations", "ItemOperations",
            wbxmlTag(
                "ItemOperations", "Fetch",
                wbxmlTag("ItemOperations", "Store", text = "Mailbox"),
                wbxmlTag("AirSyncBase", "FileReference", text = fileReference)
            )
        )
        val nodes = parse(post("ItemOperations", request))
        checkStatus("ItemOperations", Wbxml.textOf(Wbxml.find(nodes, "ItemOperations.Status")))
        val dataNode = Wbxml.find(nodes, "ItemOperations.Data")
        Wbxml.opaqueOf(dataNode)?.let { return it }
        val encoded = Wbxml.textOf(dataNode) ?: return ByteArray(0)
        return try {
            Base64.getDecoder().decode(encoded)
        } catch (e: IllegalArgumentException) {
            throw EasProtocolException("ItemOperations", null, "Invalid attachment data")
        }
    }

    suspend fun sendMail(
        mime: ByteArray,
        saveInSentItems: Boolean = true,
        clientId: String = UUID.randomUUID().toString().replace("-", "")
    ) {
        require(clientId.length in 1..40) { "EAS ClientId must contain 1..40 characters" }
        ensureProvisioned()
        val children = mutableListOf(wbxmlTag("ComposeMail", "ClientId", text = clientId))
        if (saveInSentItems) children.add(wbxmlTag("ComposeMail", "SaveInSentItems"))
        children.add(wbxmlTag("ComposeMail", "MIME", opaque = mime))
        val request = wbxmlTag("ComposeMail", "SendMail", *children.toTypedArray())
        val response = post("SendMail", request)
        if (response.isNotEmpty()) {
            val nodes = parse(response)
            checkStatus("SendMail", Wbxml.textOf(Wbxml.find(nodes, "ComposeMail.Status")))
        }
    }

    suspend fun ping(
        folderIds: List<String>,
        heartbeatSeconds: Int = 60,
        timeoutMs: Int = heartbeatSeconds * 1000 + 30_000
    ): EasPingResult {
        require(folderIds.isNotEmpty()) { "Ping requires at least one folder" }
        ensureProvisioned()
        val folders = folderIds.map { id ->
            wbxmlTag(
                "Ping", "Folder",
                wbxmlTag("Ping", "Id", text = id),
                wbxmlTag("Ping", "Class", text = "Email")
            )
        }
        val request = wbxmlTag(
            "Ping", "Ping",
            wbxmlTag("Ping", "HeartbeatInterval", text = heartbeatSeconds.toString()),
            wbxmlTag("Ping", "Folders", *folders.toTypedArray())
        )
        val nodes = parse(post("Ping", request, timeoutMs = timeoutMs))
        val status = Wbxml.textOf(Wbxml.find(nodes, "Ping.Status")).orEmpty()
        val changed = Wbxml.findAll(nodes, "Ping.Folder").mapNotNull { folder ->
            Wbxml.textOf(folder) ?: Wbxml.textOf(Wbxml.find(folder.children, "Ping.Id"))
        }
        return EasPingResult(status, changed)
    }

    private fun directText(nodes: List<WbxmlNode>, path: String): String? =
        Wbxml.textOf(nodes.firstOrNull { it.path == path })
}

/** HTTPS Basic Auth transport for an on-premises EAS endpoint. */
class HttpEasTransport(
    private val endpoint: String,
    private val username: String,
    private val password: String,
    private val deviceId: String,
    private val deviceType: String = "JAEC",
    private val protocolVersion: String = "14.1"
) : EasTransport {
    init {
        val url = URL(endpoint)
        require(url.protocol.equals("https", ignoreCase = true)) {
            "EAS Basic Auth requires an HTTPS endpoint"
        }
    }

    override suspend fun post(
        command: String,
        user: String,
        body: ByteArray,
        extraParams: Map<String, String>,
        timeoutMs: Int
    ): ByteArray = withContext(Dispatchers.IO) {
        val separator = if (endpoint.contains('?')) '&' else '?'
        val query = buildList {
            add("Cmd=${encode(command)}")
            add("User=${encode(user)}")
            add("DeviceId=${encode(deviceId)}")
            add("DeviceType=${encode(deviceType)}")
            extraParams.forEach { (key, value) -> add("${encode(key)}=${encode(value)}") }
        }.joinToString("&")
        val connection = URL("$endpoint$separator$query").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = timeoutMs.coerceAtMost(30_000)
            connection.readTimeout = timeoutMs
            connection.setRequestProperty("Content-Type", "application/vnd.ms-sync.wbxml")
            connection.setRequestProperty("Accept", "application/vnd.ms-sync.wbxml")
            connection.setRequestProperty("MS-ASProtocolVersion", protocolVersion)
            connection.setRequestProperty("MS-ASProtocolCommand", command)
            connection.setRequestProperty("MS-ASProtocolUri", endpoint)
            connection.setRequestProperty("User-Agent", "JAEC/3.13")
            val credentials = "$username:$password".toByteArray(Charsets.UTF_8)
            connection.setRequestProperty(
                "Authorization",
                "Basic " + Base64.getEncoder().encodeToString(credentials)
            )
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.use { it.readBytes() } ?: ByteArray(0)
            if (status !in 200..299) {
                throw EasHttpException(status, "EAS $command returned HTTP $status")
            }
            response
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
