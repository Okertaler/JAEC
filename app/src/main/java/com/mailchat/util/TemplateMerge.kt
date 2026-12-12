package com.mailchat.util

import com.mailchat.service.ContactDetails

/**
 * Mail-merge for email templates (Vorlagen): replaces `$PLACEHOLDER` tokens in a template's
 * subject/body with values from the chat partner's [ContactDetails] (system address book).
 *
 * Placeholders are matched with a single regex (`$` followed by upper-case letters/underscores),
 * so overlapping names (e.g. `$NAME` vs `$NACHNAME`) are replaced correctly regardless of order.
 * Unknown placeholders are left untouched so the user can spot missing data.
 */
object TemplateMerge {

    private val PLACEHOLDER_REGEX = Regex("\\$[A-Z_]+")

    /** Replaces all known placeholders in [template] using [details]. */
    fun merge(template: String, details: ContactDetails): String {
        val values = buildValues(details)
        return PLACEHOLDER_REGEX.replace(template) { match ->
            values[match.value] ?: match.value
        }
    }

    /**
     * All known placeholder tokens (e.g. "$NAME", "$FIRMA") in a stable order. Used by the
     * template editor to offer clickable placeholder chips.
     */
    fun placeholderKeys(): List<String> = buildValues(ContactDetails()).keys.toList()

    private fun buildValues(d: ContactDetails): Map<String, String> {
        val name = d.displayName.ifBlank {
            listOf(d.givenName, d.familyName).joinToString(" ").trim().ifBlank { d.email }
        }
        return mapOf(
            "\$NAME" to name,
            "\$VORNAME" to d.givenName,
            "\$NACHNAME" to d.familyName,
            "\$TITEL" to d.title,
            "\$FIRMA" to d.company,
            "\$ABTEILUNG" to d.department,
            "\$BERUF" to d.jobTitle,
            "\$EMAIL" to d.email,
            "\$EMAIL_PRIVAT" to d.emailPrivate,
            "\$EMAIL_DIENST" to d.emailWork,
            "\$HANDY" to d.mobile,
            "\$TEL_PRIVAT" to d.phonePrivate,
            "\$TEL_DIENST" to d.phoneWork,
            "\$FAX" to d.fax,
            "\$STRASSE_PRIVAT" to d.streetPrivate,
            "\$PLZ_PRIVAT" to d.postcodePrivate,
            "\$ORT_PRIVAT" to d.cityPrivate,
            "\$LAND_PRIVAT" to d.countryPrivate,
            "\$STRASSE_DIENST" to d.streetWork,
            "\$PLZ_DIENST" to d.postcodeWork,
            "\$ORT_DIENST" to d.cityWork,
            "\$LAND_DIENST" to d.countryWork,
            "\$GEBURTSTAG" to d.birthday,
            "\$NOTIZ" to d.note,
            "\$WEBSEITE" to d.website,
            "\$ANREDE" to deriveAnrede(d),
            "\$ADRESSE_PRIVAT" to formatAddress(d, name, private = true),
            "\$ADRESSE_DIENST" to formatAddress(d, name, private = false)
        )
    }

    /**
     * Derives a German salutation (Herr/Frau) from the contact's title/prefix field first (explicit
     * hint) and otherwise from the given name via a curated list of common German first names.
     * Returns an empty string when the gender cannot be determined reliably.
     */
    private fun deriveAnrede(d: ContactDetails): String {
        val prefix = d.title.lowercase()
        if (prefix.contains("frau") || prefix.contains("mrs") || prefix.contains("miss") ||
            prefix.matches(Regex(".*\\bms\\b.*"))
        ) return "Frau"
        if (prefix.contains("herr") || prefix.contains("mr")) return "Herr"
        val given = d.givenName.trim().lowercase()
        if (given.isNotEmpty()) {
            if (FEMALE_NAMES.contains(given)) return "Frau"
            if (MALE_NAMES.contains(given)) return "Herr"
        }
        return ""
    }

    /** Builds a multi-line address block (name, [company, department], street, postcode city, country). */
    private fun formatAddress(d: ContactDetails, name: String, private: Boolean): String {
        val lines = mutableListOf<String>()
        if (name.isNotBlank()) lines.add(name)
        if (!private) {
            if (d.company.isNotBlank()) lines.add(d.company)
            if (d.department.isNotBlank()) lines.add(d.department)
        }
        val street = if (private) d.streetPrivate else d.streetWork
        val postcode = if (private) d.postcodePrivate else d.postcodeWork
        val city = if (private) d.cityPrivate else d.cityWork
        val country = if (private) d.countryPrivate else d.countryWork
        if (street.isNotBlank()) lines.add(street)
        val plzOrt = listOf(postcode, city).filter { it.isNotBlank() }.joinToString(" ")
        if (plzOrt.isNotBlank()) lines.add(plzOrt)
        if (country.isNotBlank()) lines.add(country)
        return lines.joinToString("\n")
    }

    // Curated lists of common German first names for the $ANREDE heuristic. Exact (case-insensitive)
    // matches only, to avoid false positives from prefixes/suffixes. When the given name is not in
    // either list the salutation is left empty rather than guessed.
    private val FEMALE_NAMES = setOf(
        "anna", "maria", "marie", "sophie", "sofia", "lena", "laura", "lisa", "julia", "julie",
        "sarah", "sara", "katharina", "katrin", "kathrin", "katja", "andrea", "sandra", "sabine",
        "petra", "monika", "christine", "christiane", "ursula", "renate", "heike", "birgit", "gabi",
        "gabriela", "ingrid", "irmgard", "elfriede", "gerda", "heidi", "helga", "hannelore", "emma",
        "mia", "hannah", "mathilde", "clara", "amalia", "emilia", "lina", "nele", "isabell",
        "isabella", "theresa", "teresa", "anne", "ana", "barbara", "brigitte", "christa", "doris",
        "edith", "elke", "eva", "franziska", "gertrud", "greta", "hilde", "ilse", "irma", "josefine",
        "judith", "karin", "klaudia", "leonie", "ludmilla", "magdalena", "manuela", "marlene",
        "melanie", "nadine", "natalie", "nicole", "olivia", "paula", "regine", "ruth", "silvia",
        "simone", "stefanie", "susanne", "tamara", "tanja", "ulla", "valentina", "vera", "veronica",
        "yvonne"
    )

    private val MALE_NAMES = setOf(
        "michael", "thomas", "andreas", "christian", "daniel", "markus", "marco", "martin", "jan",
        "tim", "david", "felix", "jonas", "leon", "luca", "luka", "paul", "peter", "klaus", "werner",
        "hans", "franz", "josef", "joseph", "anton", "max", "heinrich", "heinz", "gerhard", "dieter",
        "jurgen", "jürgen", "karl", "kurt", "manfred", "otto", "ralf", "reinhard", "robert", "roland",
        "rüdiger", "rainer", "sven", "stefan", "stephan", "ulf", "volker", "wolfgang", "alexander",
        "ben", "bernd", "bernhard", "bastian", "dennis", "dominik", "emil", "erik", "fabian",
        "florian", "frederik", "friedrich", "fritz", "georg", "gregor", "gustav", "hannes", "harald",
        "hermann", "holger", "horst", "hugo", "jakob", "johann", "johannes", "jonathan", "jochen",
        "joachim", "justus", "kevin", "lars", "linus", "lorenz", "lucas", "ludwig", "manuel", "marc",
        "mario", "mark", "maximilian", "moritz", "niklas", "nikolai", "oliver", "oskar", "patrick",
        "philipp", "richard", "roman", "ruben", "samuel", "sebastian", "silas", "timo", "tobias",
        "tony", "vincent", "willy"
    )
}