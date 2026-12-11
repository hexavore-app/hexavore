package app.hexavore.core.uitesting

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.fail

/** La plus petite cible qu'un doigt touche sans viser (Material, WCAG 2.5.8 renforcé). */
val CIBLE_MINIMALE = 48.dp

/**
 * Ce que l'écran affiché doit à un lecteur d'écran, jugé sur chaque élément actionnable :
 * - un nom (texte ou description), sans quoi TalkBack dit « bouton, sans libellé » ;
 * - un rôle, sans quoi il ne dit pas ce que fait un toucher ;
 * - une cible d'au moins [CIBLE_MINIMALE] de côté.
 *
 * [exemptes] : des testTags écartés, chacun justifié là où il est déclaré (un lien dans une
 * phrase, que WCAG exempte de la taille).
 *
 * Tous les défauts sont rendus d'un coup : un par un, la correction d'un écran devient une
 * suite de relances.
 */
fun ComposeContentTestRule.assertAccessible(exemptes: Set<String> = emptySet()) {
    waitForIdle()
    // Chaque fenêtre : une feuille ou une boîte de dialogue a sa propre racine.
    val racines = onAllNodes(isRoot()).fetchSemanticsNodes()
    val defauts = racines.asSequence().flatMap(::actionnables)
        .filterNot { it.config.getOrNull(SemanticsProperties.TestTag) in exemptes }
        .flatMap { noeud -> defautsDe(noeud).map { "${decrit(noeud)} : $it" } }
        .toList()
    if (defauts.isNotEmpty()) fail("Accessibilité :\n" + defauts.joinToString("\n") { "- $it" })
}

/**
 * Les nœuds actionnables d'une fenêtre, sauf un voile qui la couvre entière : celui d'une
 * feuille de Material la referme au toucher, sans rôle, et rien ne permet de lui en donner
 * un. Ce n'est pas une cible qu'on vise.
 */
private fun actionnables(racine: SemanticsNode): Sequence<SemanticsNode> = sequence {
    val pile = ArrayDeque(listOf(racine))
    while (pile.isNotEmpty()) {
        val noeud = pile.removeLast()
        if (noeud.estActionnable() && noeud.boundsInRoot != racine.boundsInRoot) yield(noeud)
        pile.addAll(noeud.children)
    }
}

// `InvisibleToUser` est encore marque experimental.
@OptIn(ExperimentalComposeUiApi::class)
private fun SemanticsNode.estActionnable(): Boolean = config.getOrNull(SemanticsProperties.InvisibleToUser) == null &&
    (SemanticsActions.OnClick in config || SemanticsActions.SetText in config)

private fun ComposeContentTestRule.defautsDe(noeud: SemanticsNode): List<String> = buildList {
    val config = noeud.config
    val texte = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
    val description = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()
    val saisie = config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
    if ((texte + description + saisie).isBlank()) add("sans nom")
    // Un champ de saisie se dit « champ de saisie » sans rôle déclaré.
    if (SemanticsActions.SetText !in config && config.getOrNull(SemanticsProperties.Role) == null) add("sans rôle")
    // La taille de l'élément entier, modificateurs compris : la taille minimale que Material
    // ajoute autour d'un bouton y compte, un `size(40.dp)` aussi. La zone que Compose
    // élargit au toucher n'y compte pas : elle vaut 48 dp partout, et se chevauche.
    val mise = noeud.layoutInfo
    val (largeur, hauteur) = with(density) { mise.width.toDp() to mise.height.toDp() }
    if (largeur < CIBLE_MINIMALE || hauteur < CIBLE_MINIMALE) add("cible de $largeur x $hauteur")
}

private fun decrit(noeud: SemanticsNode): String {
    val config = noeud.config
    val tag = config.getOrNull(SemanticsProperties.TestTag)
    val role = config.getOrNull(SemanticsProperties.Role)
    // Le texte n'est qu'un indice pour qui lit l'échec : aucun test n'en juge la valeur.
    val indice = config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
        ?: config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
    return listOfNotNull(tag?.let { "[$it]" }, role?.toString(), indice?.let { "« $it »" })
        .ifEmpty { listOf("nœud ${noeud.id}") }
        .joinToString(" ")
}
