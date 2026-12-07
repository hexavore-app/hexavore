package app.hexavore.data.profile

import app.hexavore.core.database.entity.GoalEntity
import app.hexavore.core.database.entity.ProfileEntity
import app.hexavore.core.database.entity.WeightEntryEntity
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WorkActivity
import java.time.LocalDate

/**
 * Le schéma vers le domaine. Une énumération inconnue (base d'une version plus récente) se
 * replie sur la valeur la moins engageante : activité la plus basse, et moyenne des deux
 * formules pour le sexe.
 */
fun ProfileEntity.toDomain() = UserProfile(
    birthDate = LocalDate.parse(birthDate),
    sex = sex.toSex(),
    heightCm = heightCm,
    activity = activityOf(activityLevel, leisureSessions),
    unitSystem = UnitSystem.entries.firstOrNull { it.name == unitSystem } ?: UnitSystem.METRIC,
)

fun UserProfile.toEntity(now: Long) = ProfileEntity(
    birthDate = birthDate.toString(),
    sex = sex.name,
    heightCm = heightCm,
    activityLevel = activity.work.name,
    leisureSessions = activity.sessions.count,
    unitSystem = unitSystem.name,
    createdAt = now,
    updatedAt = now,
)

private fun String.toSex(): Sex = Sex.entries.firstOrNull { it.name == this } ?: Sex.UNSPECIFIED

/**
 * L'activité : un métier et des séances, lus ensemble. Un ancien niveau unique (fichier
 * bricolé, base plus récente) se traduit en couple, plutôt que « debout, aucune séance ».
 */
private fun activityOf(work: String, sessions: Int): Activity {
    val known = WorkActivity.entries.firstOrNull { it.name == work } ?: return Activity.ofLegacy(work)
    // Hors plage, on ramene dans la plage : un profil ne se refuse pas pour un entier.
    return Activity(known, WeeklySessions(sessions.coerceIn(0, WeeklySessions.MAX_SESSIONS)))
}

fun WeightEntryEntity.toDomain() = WeightEntry(date = LocalDate.parse(date), weightKg = weightKg)

fun WeightEntry.toEntity(id: String, now: Long) =
    WeightEntryEntity(id = id, date = date.toString(), weightKg = weightKg, createdAt = now)

fun GoalEntity.toDomain() = Goal(
    id = GoalId(id),
    startedAt = LocalDate.parse(startedAt),
    endedAt = endedAt?.let(LocalDate::parse),
    origin = GoalOrigin.entries.firstOrNull { it.name == origin } ?: GoalOrigin.CALCULATED,
    strategy = GoalStrategy.entries.firstOrNull { it.name == strategy } ?: GoalStrategy.MAINTAIN,
    targetWeightKg = targetWeightKg,
    targetDate = targetDate?.let(LocalDate::parse),
    daily = DailyGoal(
        kcal = kcal,
        protein = proteinG,
        carbs = carbG,
        sugars = sugarG,
        fat = fatG,
        fiber = fiberG,
    ),
)

fun Goal.toEntity(now: Long) = GoalEntity(
    id = id.value,
    startedAt = startedAt.toString(),
    endedAt = endedAt?.toString(),
    // C'est `active_key`, pas `ended_at`, qui porte l'invariant : deux NULL ne se heurtent
    // jamais en SQLite.
    activeKey = if (endedAt == null) GoalEntity.ACTIVE else id.value,
    origin = origin.name,
    strategy = strategy.name,
    targetWeightKg = targetWeightKg,
    targetDate = targetDate?.toString(),
    kcal = daily.kcal,
    proteinG = daily.protein,
    carbG = daily.carbs,
    sugarG = daily.sugars,
    fatG = daily.fat,
    fiberG = daily.fiber,
    createdAt = now,
)
