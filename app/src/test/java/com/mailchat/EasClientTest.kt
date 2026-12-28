package com.mailchat

import com.mailchat.network.eas.EasClient
import com.mailchat.network.eas.EasTransport
import com.mailchat.network.eas.Wbxml
import com.mailchat.network.eas.wbxmlTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class EasClientTest {

    private data class Request(
        val command: String,
        val body: ByteArray,
        val extraParams: Map<String, String>
    )

    private class FakeTransport : EasTransport {
        val requests = mutableListOf<Request>()
        private val responses = mutableMapOf<String, ArrayDeque<ByteArray>>()

        fun enqueue(command: String, vararg values: ByteArray) {
            responses.getOrPut(command) { ArrayDeque() }.addAll(values)
        }

        override suspend fun post(
            command: String,
            user: String,
            body: ByteArray,
            extraParams: Map<String, String>,
            timeoutMs: Int
        ): ByteArray {
            requests.add(Request(command, body, extraParams))
            val queue = responses[command] ?: error("No fake response for $command")
            return queue.removeFirst()
        }
    }

    private fun provisionResponse(key: String): ByteArray = Wbxml.render(
        wbxmlTag(
            "Provision", "Provision",
            wbxmlTag("Provision", "Status", text = "1"),
            wbxmlTag("Provision", "PolicyKey", text = key)
        )
    )

    private fun FakeTransport.withProvision() {
        enqueue("Provision", provisionResponse("temporary"), provisionResponse("final"))
    }

    @Test
    fun syncBootstrapsAndParsesAddedMessage() = runBlocking {
        val transport = FakeTransport().apply { withProvision() }
        transport.enqueue(
            "Sync",
            Wbxml.render(
                wbxmlTag(
                    "AirSync", "Responses",
                    wbxmlTag("AirSync", "SyncKey", text = "key-1"),
                    wbxmlTag(
                        "AirSync", "Add",
                        wbxmlTag("AirSync", "ServerId", text = "message-1"),
                        wbxmlTag(
                            "AirSync", "ApplicationData",
                            wbxmlTag("Email", "Subject", text = "Hello"),
                            wbxmlTag("Email", "From", text = "sender@example.org")
                        )
                    )
                )
            )
        )
        val client = EasClient(transport, "user@example.org")

        val result = client.syncFolder("inbox")

        assertEquals(listOf("Provision", "Provision", "Sync"), transport.requests.map { it.command })
        assertEquals("key-1", result.syncKey)
        assertEquals(1, result.added.size)
        assertEquals("message-1", result.added.single().serverId)
        assertEquals("Hello", result.added.single().fields["Email.Subject"])
        assertEquals("final", transport.requests.last().extraParams["PolicyKey"])
    }

    @Test
    fun sendMailWrapsMimeAsOpaqueData() = runBlocking {
        val transport = FakeTransport().apply { withProvision() }
        transport.enqueue(
            "SendMail",
            Wbxml.render(
                wbxmlTag(
                    "ComposeMail", "SendMail",
                    wbxmlTag("ComposeMail", "Status", text = "1")
                )
            )
        )
        val client = EasClient(transport, "user@example.org")
        val mime = "From: sender@example.org\r\n\r\nBody".toByteArray()

        client.sendMail(mime, clientId = "client-1")

        val request = transport.requests.last()
        assertEquals("SendMail", request.command)
        val nodes = Wbxml.Reader(request.body).parse()
        assertArrayEquals(mime, Wbxml.opaqueOf(Wbxml.find(nodes, "ComposeMail.MIME")))
        assertEquals("client-1", Wbxml.textOf(Wbxml.find(nodes, "ComposeMail.ClientId")))
    }

    @Test
    fun fetchItemParsesMimeBodyAndAttachmentMetadata() = runBlocking {
        val transport = FakeTransport().apply { withProvision() }
        val mime = "From: sender@example.org\r\n\r\nBody".toByteArray()
        transport.enqueue(
            "ItemOperations",
            Wbxml.render(
                wbxmlTag(
                    "ItemOperations", "ItemOperations",
                    wbxmlTag("ItemOperations", "Status", text = "1"),
                    wbxmlTag(
                        "ItemOperations", "Response",
                        wbxmlTag(
                            "ItemOperations", "Fetch",
                            wbxmlTag("ItemOperations", "Status", text = "1"),
                            wbxmlTag(
                                "ItemOperations", "Properties",
                                wbxmlTag(
                                    "AirSyncBase", "Body",
                                    wbxmlTag("AirSyncBase", "Type", text = "4"),
                                    wbxmlTag("AirSyncBase", "Data", opaque = mime)
                                ),
                                wbxmlTag(
                                    "AirSyncBase", "Attachment",
                                    wbxmlTag("AirSyncBase", "FileReference", text = "file-1"),
                                    wbxmlTag("AirSyncBase", "DisplayName", text = "test.txt")
                                )
                            )
                        )
                    )
                )
            )
        )
        val client = EasClient(transport, "user@example.org")

        val result = client.fetchItem("inbox", "message-1")

        assertEquals(1, result.bodies.size)
        assertArrayEquals(mime, result.bodies.single().data)
        assertEquals("file-1", result.attachments.single().fileReference)
        assertEquals("test.txt", result.attachments.single().displayName)
    }

    @Test
    fun pingReturnsChangedFolder() = runBlocking {
        val transport = FakeTransport().apply { withProvision() }
        transport.enqueue(
            "Ping",
            Wbxml.render(
                wbxmlTag(
                    "Ping", "Ping",
                    wbxmlTag("Ping", "Status", text = "1"),
                    wbxmlTag(
                        "Ping", "Folders",
                        wbxmlTag(
                            "Ping", "Folder",
                            wbxmlTag("Ping", "Id", text = "inbox")
                        )
                    )
                )
            )
        )
        val client = EasClient(transport, "user@example.org")

        val result = client.ping(listOf("inbox"), heartbeatSeconds = 1, timeoutMs = 1000)

        assertEquals("1", result.status)
        assertEquals(listOf("inbox"), result.changedFolderIds)
    }
}
