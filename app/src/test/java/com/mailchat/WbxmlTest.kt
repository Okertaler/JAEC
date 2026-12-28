package com.mailchat

import com.mailchat.network.eas.Wbxml
import com.mailchat.network.eas.wbxmlTag
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class WbxmlTest {

    @Test
    fun textAndPageSwitchRoundTrip() {
        val request = wbxmlTag(
            "AirSync", "Sync",
            wbxmlTag(
                "AirSync", "Collections",
                wbxmlTag(
                    "AirSync", "Collection",
                    wbxmlTag("AirSync", "SyncKey", text = "0"),
                    wbxmlTag("Email", "Subject", text = "Grüße")
                )
            )
        )

        val nodes = Wbxml.Reader(Wbxml.render(request)).parse()

        assertEquals("0", Wbxml.textOf(Wbxml.find(nodes, "AirSync.SyncKey")))
        assertEquals("Grüße", Wbxml.textOf(Wbxml.find(nodes, "Email.Subject")))
    }

    @Test
    fun opaqueMimeDataRoundTrip() {
        val mime = byteArrayOf(0, 1, 2, 127, -1, 65, 66, 67)
        val request = wbxmlTag(
            "ComposeMail", "SendMail",
            wbxmlTag("ComposeMail", "ClientId", text = "client-1"),
            wbxmlTag("ComposeMail", "SaveInSentItems"),
            wbxmlTag("ComposeMail", "MIME", opaque = mime)
        )

        val nodes = Wbxml.Reader(Wbxml.render(request)).parse()

        assertNotNull(Wbxml.find(nodes, "ComposeMail.SaveInSentItems"))
        assertArrayEquals(mime, Wbxml.opaqueOf(Wbxml.find(nodes, "ComposeMail.MIME")))
        assertEquals("client-1", Wbxml.textOf(Wbxml.find(nodes, "ComposeMail.ClientId")))
    }

    @Test
    fun leavesExposesApplicationDataFields() {
        val response = wbxmlTag(
            "AirSync", "Responses",
            wbxmlTag(
                "AirSync", "Add",
                wbxmlTag(
                    "AirSync", "ApplicationData",
                    wbxmlTag("Email", "Subject", text = "Newsletter"),
                    wbxmlTag("Email", "From", text = "sender@example.org")
                )
            )
        )

        val nodes = Wbxml.Reader(Wbxml.render(response)).parse()
        val fields = Wbxml.leaves(Wbxml.find(nodes, "AirSync.ApplicationData")?.children.orEmpty())

        assertEquals("Newsletter", fields["Email.Subject"])
        assertEquals("sender@example.org", fields["Email.From"])
    }
}
