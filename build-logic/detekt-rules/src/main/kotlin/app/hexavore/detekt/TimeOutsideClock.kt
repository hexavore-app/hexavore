package app.hexavore.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import io.gitlab.arturbosch.detekt.api.config
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile

/**
 * Interdit de lire l'horloge système hors d'une implémentation de `Clock`. Filtre sur le
 * nom de fichier : les globs de detekt dépendent du séparateur.
 */
class TimeOutsideClock(config: Config = Config.empty) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "TimeOutsideClock",
            severity = Severity.Defect,
            description = MESSAGE,
            debt = Debt.TWENTY_MINS,
        )

    /** Les fichiers autorisés ; l'allonger se discute en revue. */
    private val allowedFileNames: List<String> by config(listOf("SystemClock.kt"))

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        if (expression.containingKtFile.bareFileName() in allowedFileNames) return

        val callee = expression.calleeExpression?.text ?: return
        val receiver =
            (expression.parent as? KtDotQualifiedExpression)
                ?.takeIf { it.selectorExpression === expression }
                ?.receiverExpression
                ?.text

        val readsTheSystemClock =
            when (callee) {
                "currentTimeMillis", "nanoTime" -> true
                "now" -> receiver == null || receiver in TIME_TYPES
                "systemUTC", "systemDefaultZone" -> true
                "getInstance" -> receiver == "Calendar"
                else -> false
            }

        if (readsTheSystemClock) {
            report(CodeSmell(issue, Entity.from(expression), MESSAGE))
        }
    }

    /** Le nom du fichier sans chemin, quel que soit le séparateur. */
    private fun KtFile.bareFileName(): String = name.substringAfterLast('/').substringAfterLast('\\')

    private companion object {
        val TIME_TYPES =
            setOf(
                "Instant",
                "LocalDate",
                "LocalDateTime",
                "LocalTime",
                "OffsetDateTime",
                "OffsetTime",
                "Year",
                "YearMonth",
                "ZonedDateTime",
            )

        const val MESSAGE =
            "Lecture directe de l'horloge systeme. Le temps se lit par le port Clock injecte. " +
                "La moitie de cette application depend du temps (journees, semaines, tendances, " +
                "frontiere de minuit) et un appel direct rend ce code intestable autrement qu'avec " +
                "des Thread.sleep. Rattraper cette decision plus tard, c'est rouvrir chaque fichier. " +
                "Voir docs/architecture.md."
    }
}
