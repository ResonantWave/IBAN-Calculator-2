package com.ionicbyte.ibancalculator

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val ads = AdSession(this)
        store = Store(this, ads)
        setContent {
            val palette = if (isSystemInDarkTheme()) darkColorScheme(
                primary = Color(0xFF6BDCC8), onPrimary = Color(0xFF00382F),
                primaryContainer = Color(0xFF124F49), onPrimaryContainer = Color(0xFFBAF4E7),
                background = Color(0xFF101D20), surface = Color(0xFF101D20),
                surfaceContainer = Color(0xFF1B2C31), onSurfaceVariant = Color(0xFFBAD0D1)
            ) else lightColorScheme(
                primary = Color(0xFF00665C), onPrimary = Color.White,
                primaryContainer = Color(0xFFBAF4E7), onPrimaryContainer = Color(0xFF003C36),
                background = Color(0xFFF1F8F7), surface = Color(0xFFF1F8F7),
                surfaceContainer = Color.White, onSurfaceVariant = Color(0xFF40575A)
            )
            MaterialTheme(colorScheme = palette) { Calculator(ads, store) }
        }

    }

    private lateinit var store: Store

    override fun onDestroy() {
        store.close()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        store.refresh()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Calculator(ads: AdSession, store: Store, model: AccountModel = viewModel()) {
    val state by model.screen.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Box(Modifier.safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(painterResource(R.drawable.brand), null, Modifier.size(44.dp))
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    PrimaryTabRow(selectedTabIndex = state.page.ordinal) {
                        Page.entries.forEach { page ->
                            Tab(selected = page == state.page, onClick = {
                                focus.clearFocus()
                                model.select(page)
                            }, text = { Text(stringResource(page.title), fontSize = 13.sp) })
                        }
                    }
                    when (state.page) {
                        Page.GUIDE -> Guide(ads, store)
                        else -> Form(state, model, ads)
                    }
                }
                val showBanner = state.bannerEligible
                if (ads.ready && showBanner && !WindowInsets.isImeVisible && LocalWindowInfo.current.containerSize.height > with(LocalDensity.current) { 600.dp.roundToPx() }) {
                    Banner()
                }
            }
        }
    }
}

@Composable
private fun CountryPicker(model: AccountModel, country: Country) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val locale = LocalConfiguration.current.locales[0]
    val focus = LocalFocusManager.current
    OutlinedButton({
        focus.clearFocus()
        query = ""
        open = true
    }, Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("country")) {
        Text("${country.flag}   ${country.code}  ·  ${country.name(locale)}   ▾")
    }
    if (!open) return
    fun fold(text: String) = java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    val all = remember(locale) { Registry.countries.values.sortedBy { fold(it.name(locale)) } }
    val search = fold(query.trim())
    val matches = all.filter { fold(it.name(locale)).contains(search) || it.code.lowercase().startsWith(search) }
        .sortedByDescending { it.code.equals(search, true) }
    AlertDialog(onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.choose)) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("search"),
                    singleLine = true, label = { Text(stringResource(R.string.search)) })
                if (matches.isEmpty()) Text(stringResource(R.string.none))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(matches, key = { it.code }) { item ->
                        TextButton({
                            model.country(item.code)
                            open = false
                        }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("country-${item.code}")) {
                            Text("${item.flag}   ${item.code}  ·  ${item.name(locale)}", Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text(stringResource(R.string.close)) } })
}

@Composable
private fun Form(state: Screen, model: AccountModel, ads: AdSession) {
    val checking = state.page == Page.CHECK
    val normalized = Iban.clean(state.input)
    val selected = Registry.countries.getValue(state.code)
    val detected = Registry.countries[normalized.take(2)]
    val result = state.outcome?.iban
    val error = state.outcome?.error
    var masked by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val focus = LocalFocusManager.current
    val submit = { focus.clearFocus(); model.submit() }
    Text(if (checking) stringResource(R.string.validate_title) else stringResource(R.string.calculate_title),
        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!checking) CountryPicker(model, selected)
            OutlinedTextField(state.input, { model.edit(Iban.clean(it)) }, Modifier.fillMaxWidth().testTag("input"),
                label = { Text(when {
                    checking -> stringResource(R.string.full)
                    state.code == "ES" -> stringResource(R.string.ccc)
                    else -> stringResource(R.string.national)
                }) }, singleLine = true, isError = error != null,
                visualTransformation = AccountTransformation(masked),
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false,
                    keyboardType = if (!checking && selected.numeric) KeyboardType.Number else KeyboardType.Ascii,
                    imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }))
            val rule = if (checking) detected else selected
            val types = if (checking) "aann" + (rule?.types ?: "") else selected.types
            val wrong = normalized.indices.firstOrNull { i ->
                when (types.getOrNull(i)) {
                    'a' -> normalized[i] !in 'A'..'Z'
                    'n' -> normalized[i] !in '0'..'9'
                    'c' -> normalized[i] !in 'A'..'Z' && normalized[i] !in '0'..'9'
                    else -> false
                }
            }
            val hint = when {
                error == Problem.COUNTRY -> stringResource(R.string.bad_country)
                wrong != null -> stringResource(R.string.character) + " " + (wrong + 1)
                error == Problem.CCC -> stringResource(R.string.bad_ccc)
                error == Problem.CHECKSUM -> stringResource(R.string.bad_iban)
                error != null -> stringResource(R.string.length_error) + " · ${types.length}"
                rule == null -> stringResource(R.string.detect)
                checking -> "${rule.flag}  ${rule.name(locale)} · ${normalized.length}/${types.length}"
                else -> {
                    val labels = mapOf('n' to stringResource(R.string.number), 'a' to stringResource(R.string.letter),
                        'c' to stringResource(R.string.mixed))
                    val format = if (rule.numeric) "${rule.length} ${labels['n']}" else
                        rule.groups.joinToString(" + ") { (n, type) -> "$n × ${labels[type]}" }
                    "$format · ${normalized.length}/${types.length}"
                }
            }
            Text(hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = if (error != null || wrong != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            if (result == null) Button(submit, Modifier.fillMaxWidth().heightIn(min = 50.dp),
                enabled = state.input.isNotBlank()) {
                Text(stringResource(if (checking) R.string.validate else R.string.calculate))
            }
            if (state.input.isNotEmpty()) FlowRow {
                TextButton({
                    focus.clearFocus()
                    model.edit("")
                    if (!checking && result != null) ads.restartCalculation()
                }) { Text(stringResource(if (!checking && result != null) R.string.restart else R.string.clear)) }
                TextButton({ masked = !masked }) { Text(stringResource(if (masked) R.string.show else R.string.mask)) }
            }
        }
    }
    if (result != null) ResultCard(result, checking, masked)
    Text(stringResource(when {
        result != null -> R.string.warning
        checking -> R.string.paste
        else -> R.string.instruction
    }), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(R.string.offline), style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun Heading(label: String) {
    Text(label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun ResultCard(result: String, checked: Boolean, masked: Boolean) {
    val context = LocalContext.current
    fun copy(value: String) {
        val clip = ClipData.newPlainText("IBAN", value)
        clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }
    Panel {
        Heading(stringResource(if (checked) R.string.valid else R.string.result))
        val shown = if (masked) result.take(2) + "•".repeat(result.length - 2) else result
        Text(shown.chunked(4).joinToString(" "), fontSize = 20.sp, lineHeight = 28.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontWeight = FontWeight.Bold)
        if (!masked) {
            FlowRow {
                TextButton({ copy(result) }) { Text(stringResource(R.string.compact)) }
                TextButton({ copy(result.chunked(4).joinToString(" ")) }) { Text(stringResource(R.string.spaced)) }
            }
            HorizontalDivider()
            Text(stringResource(R.string.parts), fontWeight = FontWeight.Bold)
            partsOf(result).forEach { (id, value) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val label = stringResource(id)
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                        Text(value, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    }
                    val copyLabel = stringResource(R.string.copy)
                    TextButton({ copy(value) }, Modifier.semantics { contentDescription = "$copyLabel $label" }) { Text(copyLabel) }
                }
            }
        }
    }
}

@Composable
private fun Guide(ads: AdSession, store: Store) {
    val locale = LocalConfiguration.current.locales[0]
    Heading(stringResource(R.string.how))
    Text(stringResource(R.string.intro))
    for ((code, example) in listOf("ES" to "ES91 2100 0418 4502 0005 1332", "GB" to "GB29 NWBK 6016 1331 9268 19")) {
        val country = Registry.countries.getValue(code)
        Panel {
            Heading("${country.flag}  ${country.name(locale)} · $code")
            Text(stringResource(if (code == "ES") R.string.es_example else R.string.gb_example))
            Text(example, fontWeight = FontWeight.Bold)
        }
    }
    Text(stringResource(R.string.scope))
    if (ads.ready && !store.owned) GuideAd()
    Text(stringResource(R.string.warning))
    if (store.owned) Text(stringResource(R.string.owned))
    else {
        store.price?.let { price ->
            Text(stringResource(R.string.once))
            Button({ store.buy() }, enabled = store.notice != R.string.pending) {
                Text(stringResource(R.string.purchase) + " · " + price)
            }
        }
        TextButton({ store.restore() }) { Text(stringResource(R.string.restore)) }
        if (store.notice != 0) Text(stringResource(store.notice))
    }
    Heading(stringResource(R.string.privacy))
    Text("Ionic Byte · ibancalculator@nixijav.com")
    Text(stringResource(R.string.local_only))
    Text(stringResource(R.string.disclosure))
    if (ads.privacyOptions) OutlinedButton(ads::privacy) { Text(stringResource(R.string.choices)) }
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    TextButton({
        try {
            uri.openUri("https://policies.google.com/technologies/partner-sites")
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.no_browser, Toast.LENGTH_SHORT).show()
        }
    }) { Text(stringResource(R.string.google)) }
}
