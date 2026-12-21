package com.mailchat.util

/**
 * Minimaler iCalendar (RFC 5545) Parser für eingehende Termin-Einladungen.
 *
 * Extrahiert aus dem ersten VEVENT einer .ics-Datei:
 *  - METHOD (REQUEST/REPLY/PUBLISH/...), UID, SEQUENCE
 *  - DTSTART/DTEND (Ganztage via VALUE=DATE oder "floating" lokale Zeiten ohne TZID)
 *  - SUMMARY, LOCATION, DESCRIPTION
 *  - ORGANIZER (mailto-Adresse + Anzeigename) und ATTENDEE-Adressen
 *
 * Zeilen-Unfolding (RFC 5545: CRLF + Space/Tab = Fortsetzung) und Text-Escaping
 * (\\, \;, \,, \n) werden behandelt. unbekannte Eigenschaften werden ignoriert.
 */
object IcsParser {

    /** Die Art der iCalendar-Nachricht (RFC 5546, METHOD-Parameter). */
    enum class Method { REQUEST, REPLY, CANCEL, PUBLISH, ADD, COUNTER, UNKNOWN }

    /** Antwortstatus eines Teilnehmers (PARTSTAT, RFC 5546). */
    enum class PartStat { ACCEPTED, DECLINED, TENTATIVE, NEEDS_ACTION, COMPLETED, UNKNOWN }

    /** Ein geparstes VEVENT (nur die für die Einladung relevanten Felder). */
    data class VEvent(
        val uid: String = "",
        val sequence: Int = 0,
        val dtStamp: String = "",
        val summary: String = "",
        val location: String = "",
        val description: String = "",
        val startDate: String = "",   // "YYYY-MM-DD"
        val startTime: String = "",   // "HH:mm" (leer bei Ganztagesterminen)
        val endDate: String = "",     // "YYYY-MM-DD" (exklusive DTEND bei Ganztage → hier schon inkl.)
        val endTime: String = "",     // "HH:mm"
        val allDay: Boolean = false,
        val organizerEmail: String = "",
        val organizerName: String = "",
        val attendees: List<String> = emptyList()
    ) {
        /** True, wenn DTSTART/DTEND gültig geparst wurden. */
        val hasDates: Boolean get() = startDate.isNotBlank()
    }

    /** Das geparste VCALENDAR: METHOD + erstes VEVENT. */
    data class CalendarData(
        val method: Method = Method.UNKNOWN,
        val event: VEvent? = null
    )

    /** True, wenn die .ics-Inhalte ein VCALENDAR mit VEVENT zu enthalten scheinen. */
    fun looksLikeIcs(content: String): Boolean =
        content.contains("BEGIN:VCALENDAR", ignoreCase = true) &&
            content.contains("BEGIN:VEVENT", ignoreCase = true)

    /**
     * Parst den ICS-Inhalt. Gibt null zurück, wenn kein VEVENT gefunden wurde.
     * Bei METHOD:REPLY wird das erste VEVENT als Antwort-Datum geliefert (mit PARTSTAT
     * des ersten ATTENDEE-Eintrags, der einen hat).
     */
    fun parse(content: String): CalendarData? {
        val lines = unfold(content)
        if (lines.isEmpty()) return null

        var method = Method.UNKNOWN
        var inEvent = false
        var event: VEvent? = null
        // Sammler für das aktuelle VEVENT:
        var uid = ""; var seq = 0; var dtStamp = ""
        var summary = ""; var location = ""; var description = ""
        var start = ""; var end = ""
        var allDay = false
        var organizerEmail = ""; var organizerName = ""
        val attendees = mutableListOf<String>()
        var partStat = PartStat.UNKNOWN

        fun finishEvent(): VEvent {
            // Ganztags-DTEND ist exklusiv (RFC 5545): für die Anzeige um einen Tag reduzieren,
            // damit startDate/endDate inkl. sind (wie im Termin-Editor).
            var endDate = end
            if (allDay && end.isNotBlank()) {
                endDate = try {
                    java.time.LocalDate.parse(end).minusDays(1).toString()
                } catch (_: Exception) { end }
            }
            return VEvent(
                uid = uid, sequence = seq, dtStamp = dtStamp,
                summary = summary, location = location, description = description,
                startDate = start.substringBefore('T'), startTime = start.substringAfter('T', ""),
                endDate = endDate.substringBefore('T'), endTime = end.substringAfter('T', ""),
                allDay = allDay,
                organizerEmail = organizerEmail, organizerName = organizerName,
                attendees = attendees.toList()
            )
        }

        for (raw in lines) {
            val line = raw.trimEnd('\r', '\n')
            if (line.isBlank()) continue
            val upper = line.uppercase()
            when {
                upper.startsWith("BEGIN:VCALENDAR") -> { /* Container */ }
                upper.startsWith("BEGIN:VEVENT") -> {
                    inEvent = true
                    uid = ""; seq = 0; dtStamp = ""
                    summary = ""; location = ""; description = ""
                    start = ""; end = ""; allDay = false
                    organizerEmail = ""; organizerName = ""
                    attendees.clear()
                }
                upper.startsWith("END:VEVENT") -> {
                    if (inEvent) {
                        event = finishEvent()
                        inEvent = false
                    }
                }
                inEvent -> {
                    val (name, params, value) = splitProp(line)
                    when (name) {
                        "UID" -> uid = value
                        "SEQUENCE" -> seq = value.trim().toIntOrNull() ?: 0
                        "DTSTAMP" -> dtStamp = value
                        "SUMMARY" -> if (summary.isBlank()) summary = unescape(value)
                        "LOCATION" -> if (location.isBlank()) location = unescape(value)
                        "DESCRIPTION" -> if (description.isBlank()) description = unescape(value)
                        "DTSTART" -> {
                            allDay = params.contains("VALUE=DATE") && !params.contains("DATE-TIME")
                            start = parseDateTime(value, params)
                        }
                        "DTEND" -> end = parseDateTime(value, params)
                        "ORGANIZER" -> {
                            organizerEmail = extractMailto(value)
                            organizerName = extractCn(params)
                        }
                        "ATTENDEE" -> {
                            val mail = extractMailto(value)
                            if (mail.isNotBlank()) attendees += mail
                            val ps = extractParam(params, "PARTSTAT").uppercase()
                            val mapped = partStatFrom(ps)
                            if (mapped != PartStat.UNKNOWN && partStat == PartStat.UNKNOWN) partStat = mapped
                        }
                    }
                }
                // METHOD steht auf VCALENDAR-Ebene:
                upper.startsWith("METHOD") -> {
                    val (name, params, value) = splitProp(line)
                    if (name == "METHOD") method = methodFrom(value)
                }
            }
        }
        // METHOD auch nachträglich prüfen (steht typischerweise VOR BEGIN:VEVENT, ist aber
        // hier schon abgedeckt; Fallback für sonderbare Reihenfolgen):
        if (method == Method.UNKNOWN) {
            for (raw in lines) {
                val (name, _, value) = splitProp(raw.trimEnd('\r', '\n'))
                if (name == "METHOD") { method = methodFrom(value); break }
            }
        }
        val ev = event ?: return null
        return CalendarData(method = method, event = ev.copy())
    }

    /** PARTSTAT-Wert eines ATTENDEE (für REPLY-Mails). */
    fun partStatOf(content: String): PartStat {
        val data = parse(content) ?: return PartStat.UNKNOWN
        // parse() setzt partStat nur intern; wir leiten es hier erneut ab:
        for (raw in unfold(content)) {
            val line = raw.trimEnd('\r', '\n')
            val (name, params, _) = splitProp(line)
            if (name == "ATTENDEE") {
                val ps = extractParam(params, "PARTSTAT").uppercase()
                val mapped = partStatFrom(ps)
                if (mapped != PartStat.UNKNOWN) return mapped
            }
        }
        return PartStat.UNKNOWN
    }

    // --- iTIP: Antwort (METHOD:REPLY) bauen ---

    /**
     * Baut eine iTIP-Antwort (RFC 5546) auf eine Einladung: METHOD:REPLY mit dem
     * Original-UID/SEQUENCE und einem ATTENDEE-Eintrag mit [partStat] für [attendeeEmail].
     * [organizerEmail]/[organizerName] werden aus der Original-Einladung übernommen.
     */
    fun buildReply(
        original: VEvent,
        partStat: PartStat,
        attendeeEmail: String,
        attendeeName: String = ""
    ): String {
        val stamp = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC)
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
        fun esc(s: String): String = s
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
        fun dateCompact(d: String): String = d.replace("-", "")
        fun dateTimeCompact(d: String, t: String): String =
            "${dateCompact(d)}T${t.replace(":", "")}00"

        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//JAEC//JAEC//DE",
            "CALSCALE:GREGORIAN",
            "METHOD:REPLY",
            "BEGIN:VEVENT",
            "UID:${original.uid.ifBlank { "reply-${System.currentTimeMillis()}@mailchat" }}",
            "DTSTAMP:$stamp"
        )
        if (original.sequence > 0) lines += "SEQUENCE:${original.sequence}"
        if (original.organizerEmail.isNotBlank()) {
            val cn = if (original.organizerName.isNotBlank()) ";CN=${esc(original.organizerName)}" else ""
            lines += "ORGANIZER$cn:mailto:${original.organizerEmail}"
        }
        // Termin-Details übernehmen (damit die Antwort auch ohne Original lesbar ist):
        if (original.hasDates) {
            if (original.allDay) {
                lines += "DTSTART;VALUE=DATE:${dateCompact(original.startDate)}"
                val endExclusive = try {
                    java.time.LocalDate.parse(original.endDate).plusDays(1).toString()
                } catch (_: Exception) { original.endDate }
                lines += "DTEND;VALUE=DATE:${dateCompact(endExclusive)}"
            } else {
                lines += "DTSTART:${dateTimeCompact(original.startDate, original.startTime)}"
                lines += "DTEND:${dateTimeCompact(original.endDate, original.endTime)}"
            }
        }
        if (original.summary.isNotBlank()) lines += "SUMMARY:${esc(original.summary)}"
        val cn = if (attendeeName.isNotBlank()) ";CN=${esc(attendeeName)}" else ""
        lines += "ATTENDEE$cn;PARTSTAT=${partStat.name};ROLE=REQ-PARTICIPANT;RSVP=TRUE:mailto:$attendeeEmail"
        lines += "END:VEVENT"
        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n")
    }

    // --- Interne Helfer ---

    /** Zeilen-Unfolding: CRLF/LF + Space/Tab hängt die Zeile fort (RFC 5545 3.1). */
    private fun unfold(content: String): List<String> {
        val normalized = content.replace("\r\n", "\n").replace('\r', '\n')
        val out = mutableListOf<String>()
        for (line in normalized.split('\n')) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && out.isNotEmpty()) {
                out[out.lastIndex] = out.removeAt(out.lastIndex) + line.substring(1)
            } else {
                out += line
            }
        }
        return out
    }

    /**
     * Zerlegt eine Property-Zeile in (Name, Parameter-String, Wert).
     * Beispiel: `DTSTART;VALUE=DATE:20261215` → ("DTSTART", "VALUE=DATE", "20261215")
     */
    private fun splitProp(line: String): Triple<String, String, String> {
        val colon = line.indexOf(':')
        if (colon < 0) return Triple(line.uppercase(), "", "")
        val namePart = line.substring(0, colon)
        val value = line.substring(colon + 1)
        val semi = namePart.indexOf(';')
        return if (semi < 0) {
            Triple(namePart.uppercase(), "", value)
        } else {
            Triple(namePart.substring(0, semi).uppercase(), namePart.substring(semi + 1), value)
        }
    }

    /** Parst einen DTSTART/DTEND-Wert ("20261215" oder "20261215T140000Z") in ISO-Form. */
    private fun parseDateTime(value: String, params: String): String {
        val v = value.trim()
        val isDateOnly = params.contains("VALUE=DATE") && !params.contains("DATE-TIME")
        return try {
            if (isDateOnly || (v.length == 8 && v.all { it.isDigit() })) {
                // "20261215" → "2026-12-15"
                "${v.substring(0, 4)}-${v.substring(4, 6)}-${v.substring(6, 8)}"
            } else if (v.length >= 13) {
                // "20261215T140000" oder "20261215T140000Z" → "2026-12-15T14:00"
                val d = "${v.substring(0, 4)}-${v.substring(4, 6)}-${v.substring(6, 8)}"
                val t = "${v.substring(9, 11)}:${v.substring(11, 13)}"
                "${d}T$t"
            } else {
                v
            }
        } catch (_: Exception) { v }
    }

    /** Extrahiert die mailto-Adresse aus einem ORGANIZER/ATTENDEE-Wert. */
    private fun extractMailto(value: String): String {
        val v = value.trim()
        return if (v.startsWith("mailto:", ignoreCase = true)) v.substring(7).trim() else v
    }

    /** Extrahiert den CN-Parameter (Anzeigename) aus dem Parameter-String. */
    private fun extractCn(params: String): String = extractParam(params, "CN")

    /** Holt einen einzelnen Parameter (z.B. PARTSTAT, CN) aus dem Parameter-String. */
    private fun extractParam(params: String, key: String): String {
        for (part in params.split(';')) {
            val p = part.trim()
            if (p.startsWith("$key=", ignoreCase = true)) {
                var v = p.substring(key.length + 1)
                // Anführungszeichen entfernen (CN="Mein Name")
                if (v.startsWith("\"") && v.endsWith("\"") && v.length >= 2) {
                    v = v.substring(1, v.length - 1)
                }
                return unescape(v)
            }
        }
        return ""
    }

    /** Entescapt einen TEXT-Wert (RFC 5545 3.3.11). */
    private fun unescape(value: String): String = value
        .replace("\\n", "\n")
        .replace("\\N", "\n")
        .replace("\\,", ",")
        .replace("\\;", ";")
        .replace("\\\\", "\\")

    private fun methodFrom(value: String): Method = when (value.trim().uppercase()) {
        "REQUEST" -> Method.REQUEST
        "REPLY" -> Method.REPLY
        "CANCEL" -> Method.CANCEL
        "PUBLISH" -> Method.PUBLISH
        "ADD" -> Method.ADD
        "COUNTER" -> Method.COUNTER
        else -> Method.UNKNOWN
    }

    private fun partStatFrom(value: String): PartStat = when (value.uppercase()) {
        "ACCEPTED" -> PartStat.ACCEPTED
        "DECLINED" -> PartStat.DECLINED
        "TENTATIVE" -> PartStat.TENTATIVE
        "NEEDS-ACTION" -> PartStat.NEEDS_ACTION
        "COMPLETED" -> PartStat.COMPLETED
        else -> PartStat.UNKNOWN
    }
}