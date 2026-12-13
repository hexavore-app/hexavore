package app.hexavore.feature.settings

import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.reminder.Reminder

/** Les nœuds que les tests désignent sans lire leur texte. */
object SettingsTestTags {
    /** « Nouveautés », dans « À propos ». */
    const val ABOUT_NEWS = "settings_about_news"

    // Les sections du hub.
    const val SECTION_PROFILE = "settings_section_profile"
    const val SECTION_AI = "settings_section_ai"
    const val SECTION_FAVORITES = "settings_section_favorites"
    const val SECTION_CONTRIBUTION = "settings_section_contribution"
    const val SECTION_BACKUP = "settings_section_backup"
    const val SECTION_PHOTOS = "settings_section_photos"
    const val SECTION_NOTICES = "settings_section_notices"
    const val SECTION_APPEARANCE = "settings_section_appearance"
    const val SECTION_CONTACT = "settings_section_contact"
    const val SECTION_ABOUT = "settings_section_about"

    // La sauvegarde.
    const val EXPORT = "settings_backup_export"
    const val IMPORT = "settings_backup_import"
    const val UNDO = "settings_backup_undo"
    const val ERASE = "settings_backup_erase"
    const val ERASE_WORD = "settings_backup_erase_word"

    // Les boîtes de confirmation.
    const val DIALOG_CONFIRM = "settings_dialog_confirm"
    const val DIALOG_CANCEL = "settings_dialog_cancel"

    // L'IA.
    const val AI_KEY = "settings_ai_key"
    const val AI_REVEAL = "settings_ai_reveal"
    const val AI_GET_KEY = "settings_ai_get_key"
    const val AI_PASTE = "settings_ai_paste"
    const val AI_ADVANCED = "settings_ai_advanced"
    const val AI_VALIDATE = "settings_ai_validate"

    /** La carte d'un fournisseur. */
    fun provider(provider: AiProvider): String = "settings_ai_provider_${provider.name}"

    // Les avis, les rappels, les photos.
    const val TIPS = "settings_tips"
    const val PHOTOS_KEEPING = "settings_photos_keeping"
    const val PHOTOS_ERASE = "settings_photos_erase"

    /** L'interrupteur d'un avis. */
    fun notice(notice: Notice): String = "settings_notice_${notice.name}"

    /** L'interrupteur d'un rappel. */
    fun reminder(reminder: Reminder): String = "settings_reminder_${reminder.name}"

    /** L'heure d'un rappel. */
    fun reminderTime(reminder: Reminder): String = "settings_reminder_time_${reminder.name}"

    // L'écran qui explique comment obtenir une clé.
    const val KEY_OPEN_SITE = "settings_key_open_site"
    const val KEY_BACK = "settings_key_back"

    /** Une carte de lien, par son adresse. */
    fun link(address: String): String = "settings_link_$address"

    /** Un favori de la liste des réglages. */
    fun favorite(id: FavoriteDishId): String = "settings_favorite_${id.value}"

    // Le profil.
    const val PROFILE_EDIT = "settings_profile_edit"
    const val PROFILE_SAVE = "settings_profile_save"
    const val PROFILE_CLOSE = "settings_profile_close"
    const val PROFILE_UNREADABLE = "settings_profile_unreadable"

    /** « Garder ma date quand même », sous une échéance trop rapide. */
    const val PROFILE_KEEP_FAST_DATE = "settings_profile_keep_fast_date"

    /** Une ligne à choix unique de l'apparence : son option, par son nom. */
    fun choice(option: Any?): String = "settings_choice_$option"
}
