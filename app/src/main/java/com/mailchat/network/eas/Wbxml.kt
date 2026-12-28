package com.mailchat.network.eas

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/** A WBXML element used to build an EAS request. */
data class WbxmlElement(
    val page: String,
    val name: String,
    val text: String? = null,
    val opaque: ByteArray? = null,
    val children: List<WbxmlElement> = emptyList()
)

/** A parsed WBXML node. Text and opaque values are represented by synthetic child nodes. */
data class WbxmlNode(
    val path: String,
    val text: String? = null,
    val opaque: ByteArray? = null,
    val children: List<WbxmlNode> = emptyList()
)

fun wbxmlTag(
    page: String,
    name: String,
    vararg children: WbxmlElement,
    text: String? = null,
    opaque: ByteArray? = null
): WbxmlElement = WbxmlElement(page, name, text, opaque, children.toList())

/** Minimal MS-ASWBXML writer/reader for the EAS commands used by JAEC. */
object Wbxml {
    private const val SWITCH_PAGE = 0x00
    private const val END = 0x01
    private const val STR_I = 0x03
    private const val OPAQUE = 0xC3

    private val pageIndexes = mapOf(
        "AirSync" to 0,
        "Email" to 2,
        "FolderHierarchy" to 7,
        "Ping" to 13,
        "Provision" to 14,
        "AirSyncBase" to 17,
        "Settings" to 18,
        "ItemOperations" to 20,
        "ComposeMail" to 21
    )
    private val pageNames = pageIndexes.entries.associate { (name, index) -> index to name }

    // Token values are from MS-ASWBXML. Only the codepages needed for mail sync,
    // provisioning, item retrieval and SendMail are included.
    private val tokens = mapOf(
        "AirSync" to mapOf(
            "Sync" to 0x05, "Responses" to 0x06, "Add" to 0x07, "Change" to 0x08,
            "Delete" to 0x09, "Fetch" to 0x0A, "SyncKey" to 0x0B, "ClientId" to 0x0C,
            "ServerId" to 0x0D, "Status" to 0x0E, "Collection" to 0x0F, "Class" to 0x10,
            "Version" to 0x11, "CollectionId" to 0x12, "GetChanges" to 0x13,
            "MoreAvailable" to 0x14, "WindowSize" to 0x15, "Commands" to 0x16,
            "Options" to 0x17, "FilterType" to 0x18, "Truncation" to 0x19,
            "Conflict" to 0x1B, "Collections" to 0x1C, "ApplicationData" to 0x1D,
            "DeletesAsMoves" to 0x1E, "Supported" to 0x20, "SoftDelete" to 0x21,
            "MIMESupport" to 0x22, "MIMETruncation" to 0x23, "Wait" to 0x24,
            "Limit" to 0x25, "Partial" to 0x26, "MaxItems" to 0x28,
            "HeartbeatInterval" to 0x29
        ),
        "Email" to mapOf(
            "DateReceived" to 0x0F, "DisplayTo" to 0x11, "Importance" to 0x12,
            "MessageClass" to 0x13, "Subject" to 0x14, "Read" to 0x15, "To" to 0x16,
            "Cc" to 0x17, "From" to 0x18, "ReplyTo" to 0x19, "Categories" to 0x1B,
            "Category" to 0x1C, "InternetCPID" to 0x39, "Flag" to 0x3A,
            "Status" to 0x3B, "ContentClass" to 0x3C, "FlagType" to 0x3D,
            "CompleteTime" to 0x3E
        ),
        "FolderHierarchy" to mapOf(
            "DisplayName" to 0x07, "ServerId" to 0x08, "ParentId" to 0x09,
            "Type" to 0x0A, "Response" to 0x0B, "Status" to 0x0C, "Changes" to 0x0E,
            "Add" to 0x0F, "Delete" to 0x10, "Update" to 0x11, "SyncKey" to 0x12,
            "FolderCreate" to 0x13, "FolderDelete" to 0x14, "FolderUpdate" to 0x15,
            "FolderSync" to 0x16, "Count" to 0x17
        ),
        "Ping" to mapOf(
            "Ping" to 0x05, "AutdState" to 0x06, "Status" to 0x07,
            "HeartbeatInterval" to 0x08, "Folders" to 0x09, "Folder" to 0x0A,
            "Id" to 0x0B, "Class" to 0x0C, "MaxFolders" to 0x0D
        ),
        "Provision" to mapOf(
            "Provision" to 0x05, "Policies" to 0x06, "Policy" to 0x07,
            "PolicyType" to 0x08, "PolicyKey" to 0x09, "Data" to 0x0A,
            "Status" to 0x0B, "RemoteWipe" to 0x0C, "EASProvisionDoc" to 0x0D
        ),
        "AirSyncBase" to mapOf(
            "BodyPreference" to 0x05, "Type" to 0x06, "TruncationSize" to 0x07,
            "AllOrNone" to 0x08, "Body" to 0x0A, "Data" to 0x0B,
            "EstimatedDataSize" to 0x0C, "Truncated" to 0x0D, "Attachments" to 0x0E,
            "Attachment" to 0x0F, "DisplayName" to 0x10, "FileReference" to 0x11,
            "Method" to 0x12, "ContentId" to 0x13, "ContentLocation" to 0x14,
            "IsInline" to 0x15, "NativeBodyType" to 0x16, "ContentType" to 0x17,
            "Preview" to 0x18
        ),
        "Settings" to mapOf(
            "Settings" to 0x05, "Status" to 0x06, "Get" to 0x07, "Set" to 0x08,
            "Oof" to 0x09, "OofState" to 0x0A, "StartTime" to 0x0B, "EndTime" to 0x0C,
            "OofMessage" to 0x0D, "AppliesToInternal" to 0x0E,
            "AppliesToExternalKnown" to 0x0F, "AppliesToExternalUnknown" to 0x10,
            "Enabled" to 0x11, "ReplyMessage" to 0x12, "BodyType" to 0x13,
            "DeviceInformation" to 0x16, "Model" to 0x17, "IMEI" to 0x18,
            "FriendlyName" to 0x19, "OS" to 0x1A, "OSLanguage" to 0x1B,
            "PhoneNumber" to 0x1C, "UserAgent" to 0x20
        ),
        "ItemOperations" to mapOf(
            "ItemOperations" to 0x05, "Fetch" to 0x06, "Store" to 0x07,
            "Options" to 0x08, "Range" to 0x09, "Total" to 0x0A,
            "Properties" to 0x0B, "Data" to 0x0C, "Status" to 0x0D,
            "Response" to 0x0E, "Version" to 0x0F, "Schema" to 0x10, "Part" to 0x11
        ),
        "ComposeMail" to mapOf(
            "SendMail" to 0x05, "SmartForward" to 0x06, "SmartReply" to 0x07,
            "SaveInSentItems" to 0x08, "ReplaceMime" to 0x09, "Source" to 0x0B,
            "FolderId" to 0x0C, "ItemId" to 0x0D, "LongId" to 0x0E,
            "InstanceId" to 0x0F, "MIME" to 0x10, "ClientId" to 0x11,
            "Status" to 0x12, "AccountId" to 0x13
        )
    )
    private val reverseTokens: Map<Int, Map<Int, String>> = tokens.entries.associate { (pageName, values) ->
        pageIndexes.getValue(pageName) to values.entries.associate { (name, token) ->
            (token and 0x3F) to name
        }
    }

    private class RenderState(var page: Int = 0)

    fun render(root: WbxmlElement): ByteArray {
        val out = ByteArrayOutputStream()
        // WBXML 1.3, public id 1, UTF-8, empty string table.
        out.write(byteArrayOf(0x03, 0x01, 0x6A, 0x00))
        writeElement(out, root, RenderState())
        return out.toByteArray()
    }

    private fun writeElement(out: ByteArrayOutputStream, element: WbxmlElement, state: RenderState) {
        require(element.text == null || element.opaque == null) {
            "WBXML element cannot contain both text and opaque data"
        }
        val page = pageIndexes[element.page]
            ?: throw IllegalArgumentException("Unsupported WBXML codepage: ${element.page}")
        val token = tokens[element.page]?.get(element.name)
            ?: throw IllegalArgumentException("Unsupported WBXML tag: ${element.page}.${element.name}")
        if (page != state.page) {
            out.write(SWITCH_PAGE)
            out.write(page)
            state.page = page
        }
        val hasContent = element.children.isNotEmpty() || element.text != null || element.opaque != null
        out.write(token or if (hasContent) 0x40 else 0x00)
        element.text?.let { value ->
            out.write(STR_I)
            out.write(value.toByteArray(StandardCharsets.UTF_8))
            out.write(0)
        }
        element.opaque?.let { value ->
            out.write(OPAQUE)
            writeMbUint(out, value.size)
            out.write(value)
        }
        element.children.forEach { writeElement(out, it, state) }
        if (hasContent) out.write(END)
    }

    private fun writeMbUint(out: ByteArrayOutputStream, value: Int) {
        require(value >= 0)
        val bytes = ArrayDeque<Int>()
        var remaining = value
        bytes.addFirst(remaining and 0x7F)
        remaining = remaining ushr 7
        while (remaining != 0) {
            bytes.addFirst((remaining and 0x7F) or 0x80)
            remaining = remaining ushr 7
        }
        bytes.forEach { out.write(it) }
    }

    class Reader(private val data: ByteArray) {
        private var pos = 0
        private var page = 0

        init {
            // version, public id and charset are multi-byte unsigned integers.
            readMbUint()
            readMbUint()
            readMbUint()
            val stringTableLength = readMbUint()
            pos += stringTableLength
            require(pos <= data.size) { "Invalid WBXML string table" }
        }

        fun parse(): List<WbxmlNode> = parseNodes()

        private fun parseNodes(): List<WbxmlNode> {
            val nodes = mutableListOf<WbxmlNode>()
            while (pos < data.size) {
                val value = data[pos].toInt() and 0xFF
                when (value) {
                    END -> {
                        pos++
                        return nodes
                    }
                    SWITCH_PAGE -> {
                        pos++
                        page = readByte()
                    }
                    STR_I -> {
                        pos++
                        val start = pos
                        while (pos < data.size && data[pos].toInt() != 0) pos++
                        require(pos < data.size) { "Unterminated WBXML string" }
                        val text = String(data, start, pos - start, StandardCharsets.UTF_8)
                        pos++
                        nodes.add(WbxmlNode("#text", text = text))
                    }
                    OPAQUE -> {
                        pos++
                        val length = readMbUint()
                        require(length >= 0 && pos + length <= data.size) { "Invalid WBXML opaque value" }
                        nodes.add(WbxmlNode("#opaque", opaque = data.copyOfRange(pos, pos + length)))
                        pos += length
                    }
                    else -> {
                        val hasContent = value and 0x40 != 0
                        val token = value and 0x3F
                        pos++
                        val pageName = pageNames[page] ?: "page$page"
                        val tagName = reverseTokens[page]?.get(token)
                            ?: ("0x" + token.toString(16).padStart(2, '0'))
                        val children = if (hasContent) parseNodes() else emptyList()
                        nodes.add(WbxmlNode("$pageName.$tagName", children = children))
                    }
                }
            }
            return nodes
        }

        private fun readByte(): Int {
            require(pos < data.size) { "Unexpected end of WBXML data" }
            return data[pos++].toInt() and 0xFF
        }

        private fun readMbUint(): Int {
            var result = 0
            while (true) {
                val value = readByte()
                result = (result shl 7) or (value and 0x7F)
                if (value and 0x80 == 0) return result
                require(result >= 0) { "WBXML integer is too large" }
            }
        }
    }

    fun find(nodes: List<WbxmlNode>, path: String): WbxmlNode? {
        for (node in nodes) {
            if (node.path == path) return node
            find(node.children, path)?.let { return it }
        }
        return null
    }

    fun findAll(nodes: List<WbxmlNode>, path: String): List<WbxmlNode> {
        val result = mutableListOf<WbxmlNode>()
        for (node in nodes) {
            if (node.path == path) result.add(node)
            result.addAll(findAll(node.children, path))
        }
        return result
    }

    fun textOf(node: WbxmlNode?): String? {
        if (node == null) return null
        node.text?.let { return it }
        return node.children.firstOrNull { it.path == "#text" }?.text
    }

    fun opaqueOf(node: WbxmlNode?): ByteArray? {
        if (node == null) return null
        node.opaque?.let { return it }
        return node.children.firstOrNull { it.path == "#opaque" }?.opaque
    }

    /** Flattens all textual leaves below [nodes], keyed by their full WBXML path. */
    fun leaves(nodes: List<WbxmlNode>): Map<String, String> {
        val result = mutableMapOf<String, String>()
        fun visit(items: List<WbxmlNode>) {
            for (node in items) {
                if (node.path == "#text" || node.path == "#opaque") continue
                textOf(node)?.let { result[node.path] = it }
                visit(node.children)
            }
        }
        visit(nodes)
        return result
    }
}
