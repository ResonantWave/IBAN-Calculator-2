package com.ionicbyte.ibancalculator

import org.junit.Assert.*
import org.junit.Test

class IbanTest {
    private val samples = requireNotNull(javaClass.getResourceAsStream("/registry-examples.txt"))
        .bufferedReader().use { it.readLines() }

    @Test fun registryRoundTrips() {
        assertEquals(89, samples.size)
        assertEquals(Registry.countries.keys, samples.map { it.take(2) }.toSet())
        for (sample in samples) {
            assertEquals(sample.drop(4), partsOf(sample).last().second)
            assertTrue(partsOf(sample).all { it.second.isNotEmpty() })
            assertEquals(sample, sample, Iban.calculate(sample.take(2), sample.drop(4)).iban)
            assertEquals(sample, sample, Iban.validate(sample.lowercase().chunked(4).joinToString(" - ")).iban)
        }
    }

    @Test fun rejectMutations() {
        for (sample in samples) {
            val changed = sample.replaceRange(2, 4, if (sample.substring(2,4) == "12") "13" else "12")
            assertNull(sample, Iban.validate(changed).iban)
            assertNull(Iban.validate(sample.dropLast(1)).iban)
            assertNull(Iban.validate(sample + "0").iban)
        }
    }

    @Test fun spanishChecks() {
        assertEquals("ES9121000418450200051332", Iban.calculate("ES", "2100-0418-45-0200051332").iban)
        assertNull(Iban.calculate("ES", "21000418550200051332").iban)
        assertNull(Iban.calculate("ES", "21000418460200051332").iban)
    }

    @Test fun malformed() {
        listOf("", "ES", "US1234", "FR!4", "ß", "gb29nwbk6016133192681!").forEach {
            assertNull(Iban.validate(it).iban)
        }
        assertNull(Iban.calculate("DE", "A70400440532013000").iban)
        assertNull(Iban.calculate("GB", "123460161331926819").iban)
        assertNull(Iban.calculate("US", "123456789").iban)
    }

    @Test fun staleDataAndBanners() {
        val model = AccountModel()
        model.edit("21000418450200051332")
        assertFalse(model.screen.value.bannerEligible)
        model.submit()
        assertTrue(model.screen.value.bannerEligible)
        model.edit("21000418450200051333")
        assertNull(model.screen.value.outcome)
        model.country("NL")
        assertEquals("", model.screen.value.input)
        model.select(Page.CHECK)
        model.edit("NL91ABNA0417164300")
        assertTrue(model.screen.value.bannerEligible)
        model.select(Page.GUIDE)
        assertFalse(model.screen.value.bannerEligible)
        assertEquals("", model.screen.value.full)
    }

    @Test fun interstitialCooldown() {
        val gate = InterstitialFrequency()
        assertFalse(gate.onRestart(1, true))
        assertFalse(gate.onRestart(2, true))
        assertFalse(gate.onRestart(3, false))
        assertTrue(gate.onRestart(4, true))
        assertFalse(gate.onRestart(5, true))
        assertFalse(gate.onRestart(6, true))
        assertFalse(gate.onRestart(120003, true))
        assertTrue(gate.onRestart(120004, true))
    }
}


