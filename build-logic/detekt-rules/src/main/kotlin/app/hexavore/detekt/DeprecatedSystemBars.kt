package app.hexavore.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

/**
 * Interdit `setStatusBarColor`, `setNavigationBarColor` et `SHORT_EDGES`, sans effet sous
 * Android 15 et relevés par le Play Store. Les barres se règlent dans `Theme.Hexavore` et
 * par `WindowCompat`. Lit des noms, sans résolution de types.
 */
class DeprecatedSystemBars(config: Config = Config.empty) : Rule(config) {
    override val issue: Issue =
        Issue(
            id = "DeprecatedSystemBars",
            severity = Severity.Defect,
            description = MESSAGE,
            debt = Debt.TWENTY_MINS,
        )

    override fun visitSimpleNameExpression(expression: KtSimpleNameExpression) {
        super.visitSimpleNameExpression(expression)
        if (expression.getReferencedName() !in DEPRECATED) return
        if (expression.getStrictParentOfType<KtImportDirective>() != null) return

        report(CodeSmell(issue, Entity.from(expression), MESSAGE))
    }

    private companion object {
        val DEPRECATED =
            setOf(
                "statusBarColor",
                "setStatusBarColor",
                "navigationBarColor",
                "setNavigationBarColor",
                "navigationBarDividerColor",
                "setNavigationBarDividerColor",
                "LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES",
                "enableEdgeToEdge",
            )

        const val MESSAGE =
            "Reglage de barre systeme obsolete depuis Android 15. Le Play Store le releve dans le code " +
                "de l'application, et il est sans effet pour qui vise l'API 35. Les couleurs des barres " +
                "et le mode d'encoche sont dans le theme de fenetre Theme.Hexavore, leurs icones se " +
                "reglent par WindowCompat.getInsetsController (edgeToEdgeFollowing). " +
                "Voir docs/interface.md."
    }
}
