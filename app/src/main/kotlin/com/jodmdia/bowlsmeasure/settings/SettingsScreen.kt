package com.jodmdia.bowlsmeasure.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.bowlsmeasure.BuildConfig
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.ads.LocalAds
import com.jodmdia.bowlsmeasure.core.data.AppSettings
import com.jodmdia.bowlsmeasure.core.data.JackChoice
import com.jodmdia.bowlsmeasure.core.data.SettingsRepository
import com.jodmdia.bowlsmeasure.core.data.ThemeChoice
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.core.ui.ColourDot
import com.jodmdia.bowlsmeasure.core.ui.LinkRow
import com.jodmdia.bowlsmeasure.core.ui.PlateChoice
import com.jodmdia.bowlsmeasure.core.ui.SectionTitle
import com.jodmdia.bowlsmeasure.core.ui.SwitchRow
import com.jodmdia.bowlsmeasure.core.ui.TeamColour
import com.jodmdia.bowlsmeasure.engine.measure.JackSpec
import com.jodmdia.bowlsmeasure.engine.measure.LengthUnit
import com.jodmdia.bowlsmeasure.share.ClubLogo
import com.jodmdia.bowlsmeasure.teamColourName
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: SettingsRepository, @ApplicationContext private val context: Context) : ViewModel() {
    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun change(edit: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(edit) }
    }

    suspend fun setLogo(from: Uri): Boolean {
        val ok = ClubLogo.import(context, from)
        if (ok) repo.update { it.copy(hasClubLogo = true) }
        return ok
    }

    fun removeLogo() {
        viewModelScope.launch {
            ClubLogo.remove(context)
            repo.update { it.copy(hasClubLogo = false) }
        }
    }
}

@Composable
fun SettingsRouteScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val res = LocalResources.current
    val ads = LocalAds.current
    val ad by ads.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var logoVersion by remember { mutableIntStateOf(0) }
    val logo by produceState<ImageBitmap?>(null, s?.hasClubLogo, logoVersion) { value = if (s?.hasClubLogo == true) ClubLogo.load(context)?.asImageBitmap() else null }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { if (vm.setLogo(uri)) logoVersion++ else snack.showSnackbar(res.getString(R.string.logo_failed)) }
    }
    s?.let {
        SettingsScreen(
            it, logo, ad.privacyOptionsRequired, snack, onBack, vm::change,
            onPickLogo = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onRemoveLogo = vm::removeLogo,
            onPrivacy = { if (activity != null) ads.showPrivacyOptions(activity) { failed -> if (failed) scope.launch { snack.showSnackbar(res.getString(R.string.privacy_failed)) } } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: AppSettings, logo: ImageBitmap?, privacyOptions: Boolean, snack: SnackbarHostState, onBack: () -> Unit, change: ((AppSettings) -> AppSettings) -> Unit,
    onPickLogo: () -> Unit, onRemoveLogo: () -> Unit, onPrivacy: () -> Unit,
) {
    val res = LocalResources.current
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snack) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            BoardTopBar(stringResource(R.string.settings), stringResource(R.string.back), onBack)
            Column(Modifier.weight(1f).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).widthIn(max = 640.dp)) {
                SectionTitle(stringResource(R.string.set_measuring))
                JackPicker(s, change)
                Label(R.string.set_unit)
                UnitPicker(s.unit) { u -> change { it.copy(unit = u) } }
                SwitchRow(stringResource(R.string.set_auto), s.autoDetect, { on -> change { it.copy(autoDetect = on) } }, Modifier.padding(top = 8.dp), stringResource(R.string.set_auto_detail))

                SectionTitle(stringResource(R.string.set_look))
                SwitchRow(stringResource(R.string.outdoor_mode), s.outdoor, { on -> change { it.copy(outdoor = on) } }, detail = stringResource(R.string.outdoor_detail))
                Label(R.string.set_theme)
                PlateChoice(ThemeChoice.entries, s.theme, { t -> change { it.copy(theme = t) } }, {
                    stringResource(when (it) { ThemeChoice.SYSTEM -> R.string.theme_system; ThemeChoice.LIGHT -> R.string.theme_light; ThemeChoice.DARK -> R.string.theme_dark })
                })

                SectionTitle(stringResource(R.string.set_club))
                Text(stringResource(R.string.set_club_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                var club by rememberSaveable { mutableStateOf(s.clubName) }
                OutlinedTextField(
                    club, { club = it.take(40); val v = club; change { c -> c.copy(clubName = v) } }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text(stringResource(R.string.club_name)) }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                )
                Label(R.string.club_colour)
                FlowRow { for (c in TeamColour.entries) ColourDot(c, TeamColour.of(s.clubColour) == c, res.teamColourName(c)) { change { it.copy(clubColour = c.ordinal) } } }
                Label(R.string.club_accent)
                FlowRow { for (c in TeamColour.entries) ColourDot(c, TeamColour.of(s.clubAccent) == c, res.teamColourName(c)) { change { it.copy(clubAccent = c.ordinal) } } }
                Spacer(Modifier.height(10.dp))
                if (logo != null) Image(logo, stringResource(R.string.club_logo), Modifier.heightIn(max = 96.dp).padding(bottom = 10.dp))
                BoardButton(stringResource(if (logo == null) R.string.add_logo else R.string.change_logo), onPickLogo, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_image)
                if (logo != null) {
                    Spacer(Modifier.height(10.dp))
                    BoardButton(stringResource(R.string.remove_logo), onRemoveLogo, Modifier.fillMaxWidth(), ButtonRole.PLAIN, UiR.drawable.ic_delete)
                }

                SectionTitle(stringResource(R.string.set_about))
                if (privacyOptions) LinkRow(stringResource(R.string.privacy_options), onPrivacy, detail = stringResource(R.string.privacy_options_detail))
                Text(stringResource(R.string.about_text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.about_fonts), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Label(text: Int) = Text(stringResource(text), Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)

@Composable
fun UnitPicker(unit: LengthUnit, onPick: (LengthUnit) -> Unit) = PlateChoice(LengthUnit.entries, unit, onPick, {
    stringResource(when (it) { LengthUnit.MILLIMETRES -> R.string.unit_mm; LengthUnit.CENTIMETRES -> R.string.unit_cm; LengthUnit.INCHES -> R.string.unit_in })
})

/** The jack is the ruler of every measurement, so this choice comes with a word on why it matters. */
@Composable
fun JackPicker(s: AppSettings, change: ((AppSettings) -> AppSettings) -> Unit) {
    Text(stringResource(R.string.set_jack), Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(R.string.set_jack_detail), Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PlateChoice(JackChoice.entries, s.jack, { j -> change { it.copy(jack = j) } }, {
        stringResource(when (it) { JackChoice.GRASS -> R.string.jack_grass; JackChoice.SYNTHETIC -> R.string.jack_synthetic; JackChoice.CROWN_GREEN -> R.string.jack_crown; JackChoice.MEASURED -> R.string.jack_measured })
    })
    if (s.jack != JackChoice.MEASURED) return
    val format = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1; isGroupingUsed = false } }
    var text by rememberSaveable { mutableStateOf(format.format(s.measuredJackMm)) }
    val dot = remember { DecimalFormatSymbols.getInstance().decimalSeparator }
    val value = text.trim().replace(dot, '.').replace(',', '.').toDoubleOrNull()
    val ok = value != null && value in JackSpec.MIN_MM..JackSpec.MAX_MM
    OutlinedTextField(
        text, { t ->
            text = t.take(6)
            text.trim().replace(dot, '.').replace(',', '.').toDoubleOrNull()?.takeIf { it in JackSpec.MIN_MM..JackSpec.MAX_MM }?.let { v -> change { it.copy(measuredJackMm = v) } }
        },
        Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text(stringResource(R.string.jack_diameter)) }, singleLine = true, isError = !ok, textStyle = MaterialTheme.typography.bodyLarge,
        supportingText = if (ok) null else { { Text(stringResource(R.string.jack_diameter_range, JackSpec.MIN_MM.toInt(), JackSpec.MAX_MM.toInt())) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
}
