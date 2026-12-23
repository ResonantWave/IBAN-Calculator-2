package com.ionicbyte.ibancalculator



// ISO 13616, SWIFT IBAN Registry release 103 (September 2026).
// Each token is a fixed length followed by n (digits), a (letters) or c (both).
class Country(val code: String, spec: String) {
    val groups = Regex("([0-9]+)([nac])").findAll(spec).map {
        it.groupValues[1].toInt() to it.groupValues[2].single()
    }.toList()
    val length = groups.sumOf { it.first }
    val numeric = groups.all { it.second == 'n' }
    val types = groups.joinToString("") { (size, type) -> type.toString().repeat(size) }
    private val pattern = Regex(groups.joinToString("") { (size, type) ->
        val chars = when (type) { 'n' -> "[0-9]"; 'a' -> "[A-Z]"; else -> "[A-Z0-9]" }
        "$chars{$size}"
    })
    fun accepts(value: String) = pattern.matches(value)
}

object Registry {
    val countries = """
AD 4n4n12c
AE 3n16n
AL 8n16c
AT 5n11n
AZ 4a20c
BA 3n3n8n2n
BE 3n7n2n
BG 4a4n2n8c
BH 4a14c
BI 5n5n11n2n
BR 8c5n10n1c1c
BY 4c4n16c
CH 5n12c
CR 4n14n
CY 3n5n16c
CZ 4n16n
DE 8n10n
DJ 5n5n11n2n
DK 4n9n1n
DO 4c20n
EE 2n14n
EG 4n4n17n
ES 4n4n1n1n10n
FI 3n11n
FK 2a12n
FO 4n9n1n
FR 5n5n11c2n
GB 4a6n8n
GE 2a16n
GI 4a15c
GL 4n9n1n
GR 3n4n16c
GT 4c20c
HN 4a20n
HR 7n10n
HU 3n4n1n15n1n
IE 4a6n8n
IL 3n3n13n
IQ 4a3n12n
IS 4n2n6n10n
IT 1a5n5n12c
JO 4a4n18c
KW 4a22c
KZ 3n13c
LB 4n20c
LC 4a24c
LI 5n12c
LT 5n11n
LU 3n13c
LV 4a13c
LY 3n3n15n
MC 5n5n11c2n
MD 2c18c
ME 3n13n2n
MK 3n10c2n
MN 4n12n
MR 5n5n11n2n
MT 4a5n18c
MU 4a2n2n12n3n3a
NI 4a20n
NL 4a10n
NO 4n6n1n
OM 3n16c
PK 4a16c
PL 8n16n
PS 4a21c
PT 4n4n11n2n
QA 4a21c
RO 4a16c
RS 3n13n2n
RU 9n5n15c
SA 2n18c
SC 4a2n2n16n3a
SD 2n12n
SE 3n16n1n
SI 5n8n2n
SK 4n6n10n
SM 1a5n5n12c
SO 4n3n12n
ST 4n4n11n2n
SV 4a20n
TL 3n14n2n
TN 2n3n13n2n
TR 5n1n16c
UA 6n19c
VA 3n15n
VG 4a16n
XK 4n10n2n
YE 4a4n18c
""".trim().lines().associate { line ->
        val (code, spec) = line.split(' ')
        code to Country(code, spec)
    }
}

enum class Problem { COUNTRY, FORMAT, CCC, LENGTH, CHECKSUM }
data class Outcome(val iban: String? = null, val error: Problem? = null)

object Iban {
    fun clean(value: String) = buildString {
        for (c in value) when {
            c.isWhitespace() || c == '-' -> continue
            c in 'a'..'z' -> append(c.uppercaseChar())
            else -> append(c)
        }
    }

    private fun spanishControl(digits: String): Char {
        val weights = intArrayOf(1, 2, 4, 8, 5, 10, 9, 7, 3, 6)
        val sum = digits.mapIndexed { i, c -> c.digitToInt() * weights[i] }.sum()
        return when (val result = 11 - sum % 11) {
            11 -> '0'
            10 -> '1'
            else -> result.digitToChar()
        }
    }

    fun calculate(code: String, input: String): Outcome {
        val country = Registry.countries[code] ?: return Outcome(error = Problem.COUNTRY)
        val body = clean(input)
        if (!country.accepts(body)) return Outcome(error = Problem.FORMAT)
        if (code == "ES" && (spanishControl("00" + body.take(8)) != body[8] ||
                    spanishControl(body.takeLast(10)) != body[9])) {
            return Outcome(error = Problem.CCC)
        }
        // Streaming ISO 7064 MOD 97-10. A..Z expand to the two digits 10..35.
        var remainder = 0
        for (c in body + code + "00") {
            remainder = if (c in '0'..'9') (remainder * 10 + c.digitToInt()) % 97
                else (remainder * 100 + (c - 'A') + 10) % 97
        }
        val digits = (98 - remainder).toString().padStart(2, '0')
        return Outcome(iban = code + digits + body)
    }

    fun validate(input: String): Outcome {
        val full = clean(input)
        val country = Registry.countries[full.take(2)] ?: return Outcome(error = Problem.COUNTRY)
        if (full.length != country.length + 4)
            return Outcome(error = Problem.LENGTH)
        val expected = calculate(country.code, full.drop(4))
        if (expected.error != null) return expected
        return if (expected.iban == full) expected else Outcome(error = Problem.CHECKSUM)
    }
}


