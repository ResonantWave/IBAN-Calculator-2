package com.ionicbyte.ibancalculator

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class Page(val title: Int) { CALC(R.string.calc), CHECK(R.string.check), GUIDE(R.string.guide) }

data class Screen(
    val page: Page = Page.CALC,
    val code: String = "ES",
    val domestic: String = "",
    val full: String = "",
    val submitted: Boolean = false
) {
    val input get() = if (page == Page.CHECK) full else domestic
    val outcome = when (page) {
        Page.GUIDE -> null
        Page.CALC -> if (submitted) Iban.calculate(code, domestic) else null
        Page.CHECK -> {
            val value = Iban.clean(full)
            val rule = Registry.countries[value.take(2)]
            if (submitted || value.length >= (rule?.length ?: 0) + 4) Iban.validate(full) else null
        }
    }
    val bannerEligible get() = outcome?.iban != null
}

// Account data stays in memory and is never placed in saved state or analytics.
class AccountModel : ViewModel() {
    private val state = MutableStateFlow(Screen())
    val screen = state.asStateFlow()
    fun select(page: Page) = state.update { if (page == it.page) it else Screen(page, it.code) }
    fun country(code: String) = state.update { if (code == it.code) it else Screen(code = code) }
    fun edit(input: String) {
        if (input.length > 128) {
            state.update { Screen(it.page, it.code, submitted = true) }
            return
        }
        state.update {
            if (it.page == Page.CHECK) it.copy(full = input, submitted = false)
            else it.copy(domestic = input, submitted = false)
        }
    }
    fun submit() = state.update { it.copy(submitted = true) }
}


