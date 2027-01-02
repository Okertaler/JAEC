package com.mailchat

import com.mailchat.util.ChecklistFormat
import com.mailchat.util.PollFormat
import com.mailchat.util.stripHtml
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistFormatTest {

    @Test
    fun checklistBodyHasDedicatedMarkerAndRoundTrips() {
        val body = ChecklistFormat.buildChecklistBody(
            title = "Einkauf",
            question = "Was ist zu erledigen?",
            options = listOf("Milch", "Brot"),
            checklistId = "check1",
            groupId = ChecklistFormat.newGroupId(),
            instruction = "Antwort mit X"
        )

        assertTrue(body.contains("[[checklist:"))
        val marker = ChecklistFormat.parseMarker(body)
        assertEquals("check1", marker?.checklistId)
        assertTrue(marker?.groupId?.startsWith(ChecklistFormat.GROUP_PREFIX) == true)
        val data = ChecklistFormat.parseBody(body)
        assertEquals("Einkauf", data?.title)
        assertEquals("Was ist zu erledigen?", data?.question)
        assertEquals(listOf("Milch", "Brot"), data?.options)
    }

    @Test
    fun ordinaryPollBodyIsNotAChecklist() {
        val body = "📊 Umfrage\n[ ] Option A\n[[poll:poll1:s]]"
        assertTrue(!ChecklistFormat.isChecklistBody(body))
    }

    @Test
    fun thunderbirdStrikeFormatsAreRead() {
        val html = """
            <html><body>
            <div>✅ Einkauf</div>
            <div>[ ] Milch</div>
            <div>[ ] <strike>Brot</strike></div>
            <div><strike>[ ] Käse</strike></div>
            <div><span style="text-decoration: line-through;">[ ] Eier</span></div>
            <div><s>[ ] Butter</s></div>
            [[checklist:list_group:check1]]
            </body></html>
        """.trimIndent()

        assertEquals(
            listOf("Brot", "Käse", "Eier", "Butter"),
            ChecklistFormat.parseStruckThroughOptions(html)
        )
    }

    @Test
    fun listCanOnlyCloseWhenEveryItemIsComplete() {
        assertTrue(ChecklistFormat.allItemsCompleted(2, setOf(0, 1)))
        assertTrue(!ChecklistFormat.allItemsCompleted(2, setOf(0)))
        assertTrue(!ChecklistFormat.allItemsCompleted(0, emptySet()))
    }

    @Test
    fun itemCommentsSurviveAnswerEmailRoundTrip() {
        val marker = ChecklistFormat.buildCommentsMarker(
            items = mapOf(0 to "Erledigt", 2 to "Später"),
            text = "Gesamtkommentar"
        )
        val answer = PollFormat.buildAnswerBody(
            options = listOf("A", "B", "C"),
            selected = listOf(0, 2),
            pollId = "check1",
            comment = marker
        )

        val parsed = ChecklistFormat.parseComments(answer)
        assertEquals(mapOf(0 to "Erledigt", 2 to "Später"), parsed?.items)
        assertEquals("Gesamtkommentar", parsed?.text)
        assertTrue(answer.contains(marker))
    }

    @Test
    fun unicodeStrikethroughIsRecognized() {
        val body = "[ ] M\u0336i\u0336l\u0336c\u0336h\u0336\n[ ] Brot"
        assertEquals(listOf("Milch"), ChecklistFormat.parseStruckThroughOptions(body))
    }

    @Test
    fun thunderbirdDoubleEncodedHtmlAndMarkerBreaksAreRecognized() {
        val html = """
            <div>&amp;gt [ ] Milch</div>
            <div>&amp;gt; [ ] <strike>Brot</strike></div>
            <div>[[checklist:list_group:<br>check1]]</div>
        """.trimIndent()

        assertEquals("check1", ChecklistFormat.parseMarker(html)?.checklistId)
        assertEquals("list_group", ChecklistFormat.parseMarker(html)?.groupId)
        assertEquals(listOf("Brot"), ChecklistFormat.parseStruckThroughOptions(html))
        val plain = html.stripHtml()
        assertTrue(plain.contains("> [ ] Milch"))
        assertEquals(listOf("Milch", "Brot"), PollFormat.parseAllCheckboxOptions(plain))
    }

    @Test
    fun plainTextStrikeAndUnmarkedOptionsAreHandled() {
        val body = """
            [ ] Milch
            [ ] ~~Brot~~
            ~~[ ] Käse~~
            [ ] Eier
        """.trimIndent()

        assertEquals(
            listOf("Brot", "Käse"),
            ChecklistFormat.parseStruckThroughOptions(body)
        )
        assertTrue(ChecklistFormat.parseStruckThroughOptions("[ ] Milch\n[ ] Brot").isEmpty())
    }
}
