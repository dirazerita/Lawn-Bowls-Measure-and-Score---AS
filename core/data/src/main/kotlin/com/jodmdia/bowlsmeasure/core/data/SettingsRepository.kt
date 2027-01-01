package com.jodmdia.bowlsmeasure.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.jodmdia.bowlsmeasure.engine.measure.JackSpec
import com.jodmdia.bowlsmeasure.engine.measure.LengthUnit
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

enum class JackChoice { GRASS, SYNTHETIC, CROWN_GREEN, MEASURED }

data class AppSettings(
    val unit: LengthUnit = LengthUnit.MILLIMETRES,
    val jack: JackChoice = JackChoice.GRASS,
    val measuredJackMm: Double = 63.5,
    val autoDetect: Boolean = true,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val outdoor: Boolean = false,
    val welcomed: Boolean = false,
    val clubName: String = "",
    val clubColour: Int = 3,
    val clubAccent: Int = 2,
    val hasClubLogo: Boolean = false,
) {
    val jackSpec: JackSpec
        get() = when (jack) {
            JackChoice.GRASS -> JackSpec.Grass
            JackChoice.SYNTHETIC -> JackSpec.SyntheticOrIndoor
            JackChoice.CROWN_GREEN -> JackSpec.CrownGreen
            JackChoice.MEASURED -> JackSpec.Measured(measuredJackMm)
        }
}

/** Counters that decide when an ad or a rating prompt may show. They never leave the phone. */
data class UsageCounters(
    val launches: Int = 0,
    val coreActions: Int = 0,
    val lastReviewPromptAt: Long = 0,
)

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {

    /** A file that cannot be read gives the defaults and not a crash. */
    private val prefs: Flow<Preferences> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val settings: Flow<AppSettings> = prefs.map { p ->
        val d = AppSettings()
        AppSettings(
            unit = p.enum(UNIT, d.unit),
            jack = p.enum(JACK, d.jack),
            measuredJackMm = (p[JACK_MM] ?: d.measuredJackMm).coerceIn(JackSpec.MIN_MM, JackSpec.MAX_MM),
            autoDetect = p[AUTO] ?: d.autoDetect,
            theme = p.enum(THEME, d.theme),
            outdoor = p[OUTDOOR] ?: d.outdoor,
            welcomed = p[WELCOMED] ?: d.welcomed,
            clubName = p[CLUB_NAME] ?: d.clubName,
            clubColour = p[CLUB_COLOUR] ?: d.clubColour,
            clubAccent = p[CLUB_ACCENT] ?: d.clubAccent,
            hasClubLogo = p[CLUB_LOGO] ?: d.hasClubLogo,
        )
    }.distinctUntilChanged()

    suspend fun update(change: (AppSettings) -> AppSettings) {
        val now = change(settings.first())
        store.edit { p ->
            p[UNIT] = now.unit.name
            p[JACK] = now.jack.name
            p[JACK_MM] = now.measuredJackMm
            p[AUTO] = now.autoDetect
            p[THEME] = now.theme.name
            p[OUTDOOR] = now.outdoor
            p[WELCOMED] = now.welcomed
            p[CLUB_NAME] = now.clubName
            p[CLUB_COLOUR] = now.clubColour
            p[CLUB_ACCENT] = now.clubAccent
            p[CLUB_LOGO] = now.hasClubLogo
        }
    }

    val counters: Flow<UsageCounters> = prefs.map { it.toCounters() }.distinctUntilChanged()

    suspend fun updateCounters(change: (UsageCounters) -> UsageCounters): UsageCounters {
        val after = store.edit { p -> p.put(change(p.toCounters())) }
        return after.toCounters()
    }

    private fun Preferences.toCounters() = UsageCounters(this[LAUNCHES] ?: 0, this[CORE] ?: 0, this[REVIEWED] ?: 0)

    private fun MutablePreferences.put(c: UsageCounters) {
        this[LAUNCHES] = c.launches
        this[CORE] = c.coreActions
        this[REVIEWED] = c.lastReviewPromptAt
    }

    private inline fun <reified T : Enum<T>> Preferences.enum(key: Preferences.Key<String>, default: T): T =
        enumValues<T>().firstOrNull { it.name == this[key] } ?: default

    private companion object {
        val UNIT = stringPreferencesKey("unit")
        val JACK = stringPreferencesKey("jack")
        val JACK_MM = doublePreferencesKey("jack_mm")
        val AUTO = booleanPreferencesKey("auto_detect")
        val THEME = stringPreferencesKey("theme")
        val OUTDOOR = booleanPreferencesKey("outdoor")
        val WELCOMED = booleanPreferencesKey("welcomed")
        val CLUB_NAME = stringPreferencesKey("club_name")
        val CLUB_COLOUR = intPreferencesKey("club_colour")
        val CLUB_ACCENT = intPreferencesKey("club_accent")
        val CLUB_LOGO = booleanPreferencesKey("club_logo")
        val LAUNCHES = intPreferencesKey("launches")
        val CORE = intPreferencesKey("core_actions")
        val REVIEWED = longPreferencesKey("review_prompt_at")
    }
}
