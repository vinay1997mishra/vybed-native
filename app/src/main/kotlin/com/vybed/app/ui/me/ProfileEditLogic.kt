package com.vybed.app.ui.me

/**
 * Profile edit pure logic (Batch 2 part 4, LOCAL ONLY).
 *
 * Flutter parity (`screens/personal_profile_screen.dart` + `app/app_state.dart:141–143`, verified read-only):
 * - Age / country / gender may each change at most 3 times, ever:
 *   `ageChangesRemaining = (3 - ageChangeCount).clamp(0, 3)` (same
 *   for country / gender). At 0 the row locks (lock icon, no tap).
 * - Bio: max 160 chars (`maxLength: 160`, `maxLines: 3`).
 * - Cover photo slot `cover` (1600×1000) + avatar slot; media tiles:
 *   `life_1` (Photos of life), `travel` (Travel photo), `life_2`
 *   (Life photo), `life_3` (Add another life photo).
 * - A change only counts when the saved value actually differs from
 *   the previous one (picking the same value again is not a change).
 *
 * All local-only: counts + bio + media URIs live in local prefs
 * (`ProfileEditStore` in this file); no server call.
 */

/** Max profile changes per field, ever (Flutter `3 - changeCount`). */
const val PROFILE_MAX_CHANGES: Int = 3

/** Max bio length (Flutter `maxLength: 160`). */
const val PROFILE_BIO_MAX_LENGTH: Int = 160

/** Changes left for a field changed [changeCount] times. */
fun changesRemaining(changeCount: Int): Int =
    (PROFILE_MAX_CHANGES - changeCount).coerceIn(0, PROFILE_MAX_CHANGES)

/** True when the field may still change (remaining > 0). */
fun canChangeField(changeCount: Int): Boolean = changesRemaining(changeCount) > 0

/**
 * New change count after saving [newValue] over [oldValue]: +1 only
 * when the value actually differs (re-picking the same value is
 * not a change). Flutter counts a save, not a picker open.
 */
fun nextChangeCount(oldValue: String?, newValue: String?, changeCount: Int): Int =
    if ((oldValue ?: "") != (newValue ?: "")) changeCount + 1 else changeCount

/** Bio as saved: trimmed, capped at 160 chars. */
fun sanitizedBio(bio: String): String = bio.trim().take(PROFILE_BIO_MAX_LENGTH)

/** One profile media tile (Flutter `_mediaTile` slots). */
data class ProfileMediaSlot(val slot: String, val label: String)

/** Cover + the four media tiles (Flutter `personal_profile_screen.dart:745`). */
val PROFILE_MEDIA_SLOTS: List<ProfileMediaSlot> = listOf(
    ProfileMediaSlot("cover", "Cover photo"),
    ProfileMediaSlot("life_1", "Photos of life"),
    ProfileMediaSlot("travel", "Travel photo"),
    ProfileMediaSlot("life_2", "Life photo"),
    ProfileMediaSlot("life_3", "Add another life photo"),
)

/** A profile media slot id is one of the known slots. */
fun isKnownMediaSlot(slot: String): Boolean =
    PROFILE_MEDIA_SLOTS.any { it.slot == slot }

/**
 * Local store for the profile-edit extras: bio, cover + media tile
 * URIs (local `content://` URIs from the picker — never uploaded),
 * and the age/country/gender change counts. Backed by the same
 * `vybed_local` prefs as the rest of the app.
 */
class ProfileEditStore(context: android.content.Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)

    fun bio(): String = prefs.getString(KEY_BIO, "") ?: ""
    fun setBio(bio: String) {
        prefs.edit().putString(KEY_BIO, sanitizedBio(bio)).apply()
    }

    fun mediaUri(slot: String): String? {
        if (!isKnownMediaSlot(slot)) return null
        return prefs.getString(KEY_MEDIA_PREFIX + slot, null)
    }

    fun setMediaUri(slot: String, uri: String?) {
        if (!isKnownMediaSlot(slot)) return
        val edit = prefs.edit()
        if (uri.isNullOrBlank()) edit.remove(KEY_MEDIA_PREFIX + slot)
        else edit.putString(KEY_MEDIA_PREFIX + slot, uri)
        edit.apply()
    }

    fun ageChangeCount(): Int = prefs.getInt(KEY_AGE_COUNT, 0)
    fun countryChangeCount(): Int = prefs.getInt(KEY_COUNTRY_COUNT, 0)
    fun genderChangeCount(): Int = prefs.getInt(KEY_GENDER_COUNT, 0)

    /**
     * DOB saved at signup (`AppState.applyLocalProfile`, key
     * `date_of_birth` in the same `vybed_local` prefs, `yyyy-MM-dd`
     * — e.g. `2005-12-08`). The edit screen never wrote its own
     * copy before the first save here, so without this the field
     * opened empty (R4 F17).
     */
    fun signupDob(): String? = prefs.getString(KEY_SIGNUP_DOB, null)

    /**
     * Last SAVED values — the baseline a new save is compared against.
     * The DOB falls back to the signup DOB (R4 F17): signup saved it,
     * so the field prefills — and a first save that keeps the same
     * value counts as no change, not as one of the 3 DOB changes.
     * (Edge case: clearing the field and saving still re-shows the
     * signup DOB next time — the DOB can never be blanked this way.)
     */
    fun savedDob(): String? =
        prefs.getString(KEY_SAVED_DOB, null)?.takeIf { it.isNotBlank() } ?: signupDob()
    fun savedCountry(): String? = prefs.getString(KEY_SAVED_COUNTRY, null)
    fun savedGender(): String? = prefs.getString(KEY_SAVED_GENDER, null)

    fun setSavedDob(value: String?) {
        prefs.edit().putString(KEY_SAVED_DOB, value ?: "").apply()
    }

    fun setSavedCountry(value: String?) {
        prefs.edit().putString(KEY_SAVED_COUNTRY, value ?: "").apply()
    }

    fun setSavedGender(value: String?) {
        prefs.edit().putString(KEY_SAVED_GENDER, value ?: "").apply()
    }

    fun recordAgeChange(newValue: String?, oldValue: String?) {
        prefs.edit().putInt(KEY_AGE_COUNT, nextChangeCount(oldValue, newValue, ageChangeCount())).apply()
    }

    fun recordCountryChange(newValue: String?, oldValue: String?) {
        prefs.edit().putInt(KEY_COUNTRY_COUNT, nextChangeCount(oldValue, newValue, countryChangeCount())).apply()
    }

    fun recordGenderChange(newValue: String?, oldValue: String?) {
        prefs.edit().putInt(KEY_GENDER_COUNT, nextChangeCount(oldValue, newValue, genderChangeCount())).apply()
    }

    companion object {
        const val PREFS_NAME: String = "vybed_local"
        const val KEY_BIO: String = "profile_bio"
        const val KEY_MEDIA_PREFIX: String = "profile_media_"
        const val KEY_AGE_COUNT: String = "profile_age_changes"
        const val KEY_COUNTRY_COUNT: String = "profile_country_changes"
        const val KEY_GENDER_COUNT: String = "profile_gender_changes"
        const val KEY_SAVED_DOB: String = "profile_saved_dob"
        /** Signup DOB key — mirrors AppState.KEY_DATE_OF_BIRTH (private there). */
        const val KEY_SIGNUP_DOB: String = "date_of_birth"
        const val KEY_SAVED_COUNTRY: String = "profile_saved_country"
        const val KEY_SAVED_GENDER: String = "profile_saved_gender"
    }
}
