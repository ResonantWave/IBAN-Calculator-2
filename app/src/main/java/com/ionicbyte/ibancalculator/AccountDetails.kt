package com.ionicbyte.ibancalculator

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.*
import java.util.Locale

fun Country.name(locale: Locale) = if (code == "XK") "Kosovo" else Locale.Builder().setRegion(code).build().getDisplayCountry(locale)
val Country.flag get() = code.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

// Bank and branch positions within each BBAN, one-based, registry release 103.
private val positions = mapOf(
    "AD" to (1..4 to 5..8),
    "AE" to (1..3 to null),
    "AL" to (1..3 to 4..8),
    "AT" to (1..5 to null),
    "AZ" to (1..4 to null),
    "BA" to (1..3 to 4..6),
    "BE" to (1..3 to null),
    "BG" to (1..4 to 5..8),
    "BH" to (1..4 to null),
    "BI" to (1..5 to 6..10),
    "BR" to (1..8 to 9..13),
    "BY" to (1..4 to null),
    "CH" to (1..5 to null),
    "CR" to (1..4 to null),
    "CY" to (1..3 to 4..8),
    "CZ" to (1..4 to null),
    "DE" to (1..8 to null),
    "DJ" to (1..5 to 6..10),
    "DK" to (1..4 to null),
    "DO" to (1..4 to null),
    "EE" to (1..2 to null),
    "EG" to (1..4 to 5..8),
    "ES" to (1..4 to 5..8),
    "FI" to (1..3 to null),
    "FK" to (1..2 to null),
    "FO" to (1..4 to null),
    "FR" to (1..5 to null),
    "GB" to (1..4 to 5..10),
    "GE" to (1..2 to null),
    "GI" to (1..4 to null),
    "GL" to (1..4 to null),
    "GR" to (1..3 to 4..7),
    "GT" to (1..4 to null),
    "HN" to (1..4 to null),
    "HR" to (1..7 to null),
    "HU" to (1..3 to 4..7),
    "IE" to (1..4 to 5..10),
    "IL" to (1..3 to 4..6),
    "IQ" to (1..4 to 5..7),
    "IS" to (1..2 to 3..4),
    "IT" to (2..6 to 7..11),
    "JO" to (1..4 to 5..8),
    "KW" to (1..4 to null),
    "KZ" to (1..3 to null),
    "LB" to (1..4 to null),
    "LC" to (1..4 to null),
    "LI" to (1..5 to null),
    "LT" to (1..5 to null),
    "LU" to (1..3 to null),
    "LV" to (1..4 to null),
    "LY" to (1..3 to 4..6),
    "MC" to (1..5 to 6..10),
    "MD" to (1..2 to null),
    "ME" to (1..3 to null),
    "MK" to (1..3 to null),
    "MN" to (1..4 to null),
    "MR" to (1..5 to 6..10),
    "MT" to (1..4 to 5..9),
    "MU" to (1..6 to 7..8),
    "NI" to (1..4 to null),
    "NL" to (1..4 to null),
    "NO" to (1..4 to null),
    "OM" to (1..3 to null),
    "PK" to (1..4 to null),
    "PL" to (1..8 to null),
    "PS" to (1..4 to null),
    "PT" to (1..4 to null),
    "QA" to (1..4 to null),
    "RO" to (1..4 to null),
    "RS" to (1..3 to null),
    "RU" to (1..9 to 10..14),
    "SA" to (1..2 to null),
    "SC" to (1..6 to 7..8),
    "SD" to (1..2 to null),
    "SE" to (1..3 to null),
    "SI" to (1..5 to null),
    "SK" to (1..4 to null),
    "SM" to (2..6 to 7..11),
    "SO" to (1..4 to 5..7),
    "ST" to (1..4 to 5..8),
    "SV" to (1..4 to null),
    "TL" to (1..3 to null),
    "TN" to (1..2 to 3..5),
    "TR" to (1..5 to null),
    "UA" to (1..6 to null),
    "VA" to (1..3 to null),
    "VG" to (1..4 to null),
    "XK" to (1..2 to 3..4),
    "YE" to (1..4 to 5..8)
)

fun partsOf(iban: String): List<Pair<Int, String>> = buildList {
    val code = iban.take(2)
    val body = iban.drop(4)
    val (bank, branch) = positions.getValue(code)
    fun field(range: IntRange) = body.substring(range.first - 1, range.last)
    add(R.string.bank to field(bank))
    if (branch != null) add(R.string.branch to field(branch))
    if (code == "ES") {
        add(R.string.control to body.substring(8,10))
        add(R.string.account to body.drop(10))
    }
    add(R.string.national to body)
}

class AccountTransformation(private val mask: Boolean) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val formatted = text.text.chunked(4).joinToString(" ") { if (mask) "•".repeat(it.length) else it }
        return TransformedText(AnnotatedString(formatted), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = (offset + offset / 4).coerceAtMost(formatted.length)
            override fun transformedToOriginal(offset: Int) = (offset - offset / 5).coerceAtMost(text.length)
        })
    }
}
