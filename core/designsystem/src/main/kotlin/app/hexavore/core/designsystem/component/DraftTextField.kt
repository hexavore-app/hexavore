package app.hexavore.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.Radius

/**
 * Un champ dont l'affichage ne dépend d'aucun aller-retour d'état.
 *
 * Le texte vit ici, pas dans le `ViewModel` : avec `value = state.texte`, une frappe rapide
 * arrive avant que l'état revienne, et le champ réaffiche un texte d'il y a deux caractères
 * (« Bolognaise » devient « Boognaseil »). Chaque frappe s'applique ici, puis le
 * `ViewModel` est prévenu. [initial] n'est lu qu'à la première composition.
 *
 * @param accept ce que le champ laisse entrer ; une frappe refusée ne change rien.
 * @param visualTransformation ce qui s'affiche à la place du texte : masque une clé d'API
 *   sans la remplacer.
 */
@Composable
fun DraftTextField(
    initial: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    /**
     * Les lignes visibles au repos. Au-delà d'une, la touche entrée saute une ligne au lieu
     * d'emmener au champ suivant.
     */
    minLines: Int = 1,
    /**
     * Les lignes au-delà desquelles le texte ne se déplie plus. Au-delà d'une, le début
     * d'un long libellé reste visible au lieu de défiler. Distinct de [minLines].
     */
    maxLines: Int = 1,
    /** `true` quand ce champ est celui qui manque : il se colore avec son libellé. */
    isError: Boolean = false,
    /**
     * `true` quand la valeur vient d'un modèle : contour en pointillés (jamais une couleur
     * seule). Disparaît dès qu'on touche au champ.
     */
    estimated: Boolean = false,
    /**
     * La touche d'action du clavier, quand elle déclenche quelque chose (la barre du bas).
     * Toujours avec [onImeAction].
     */
    imeAction: ImeAction? = null,
    onImeAction: () -> Unit = {},
    /** Ce qui se pose dans le champ, à droite (le bouton d'envoi de la barre du bas). */
    trailingIcon: @Composable (() -> Unit)? = null,
    /**
     * `true` pour un champ posé dans une barre : le libellé devient un texte d'invite et le
     * champ descend à [CompactHeight].
     */
    compact: Boolean = false,
    /**
     * `true` pour sélectionner tout au focus : pour une valeur qu'on remplace (une clé
     * d'API), jamais pour une qu'on corrige.
     */
    selectAllOnFocus: Boolean = false,
    accept: (String) -> Boolean = { true },
    /**
     * Ce qu'on fait d'une frappe refusée (rien par défaut). Sert à dire pourquoi une
     * virgule est refusée dans un champ d'entiers, au lieu de changer « 8,5 » en « 85 ».
     */
    onRefused: (String) -> Unit = {},
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val ink = MaterialTheme.colorScheme.onSurfaceVariant

    // A la prise de focus, pas a la composition : le curseur reste en fin de texte apres un
    // collage.
    val focused = if (selectAllOnFocus) {
        modifier.onFocusChanged { state ->
            if (state.isFocused) value = value.copy(selection = TextRange(0, value.text.length))
        }
    } else {
        modifier
    }

    // Refuser plutot que nettoyer : nettoyer reecrirait le texte et deplacerait le curseur.
    val change: (TextFieldValue) -> Unit = { candidate ->
        if (accept(candidate.text) && (minLines > 1 || candidate.text.isSingleLine())) {
            value = candidate
            onValueChange(candidate.text)
        } else if (candidate.text != value.text) {
            onRefused(candidate.text)
        }
    }

    val lines = FieldLines(min = minLines, max = maxOf(minLines, maxLines))
    val decoration = FieldDecoration(
        hint = label,
        hintColor = labelColor,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
    )

    if (compact) {
        CompactField(
            value = value,
            onValueChange = change,
            modifier = focused,
            maxLines = lines.max,
            keyboard = FieldKeyboard(
                type = keyboardType,
                action = imeAction ?: ImeAction.Default,
                onAction = onImeAction,
            ),
            decoration = decoration,
        )
        return
    }

    FormField(
        value = value,
        onValueChange = change,
        modifier = if (estimated) focused.dashedOutline(ink) else focused,
        lines = lines,
        keyboard = FieldKeyboard(
            type = keyboardType,
            action = imeAction ?: if (minLines == 1) ImeAction.Next else ImeAction.Default,
            onAction = onImeAction,
        ),
        decoration = decoration,
        isError = isError,
    )
}

/** Le champ de formulaire, avec libellé flottant et contour. */
@Composable
private fun FormField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier,
    lines: FieldLines,
    keyboard: FieldKeyboard,
    decoration: FieldDecoration,
    isError: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                text = decoration.hint,
                color = if (isError) MaterialTheme.colorScheme.error else decoration.hintColor,
            )
        },
        isError = isError,
        // `singleLine` seulement pour un champ d'une ligne.
        singleLine = lines.min == 1 && lines.max == 1,
        minLines = lines.min,
        maxLines = lines.max,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard.type, imeAction = keyboard.action),
        // La touche du clavier fait ce que fait le bouton.
        keyboardActions = KeyboardActions(
            onSend = { keyboard.onAction() },
            onDone = { keyboard.onAction() },
            onGo = { keyboard.onAction() },
        ),
        trailingIcon = decoration.trailingIcon,
        visualTransformation = decoration.visualTransformation,
        modifier = modifier,
    )
}

/** Hauteur au repos et maximum, ensemble pour ne pas les désaccorder. */
@Immutable
private data class FieldLines(val min: Int, val max: Int)

/**
 * Le même champ, plus bas, pour une barre. Bâti sur `BasicTextField` et la décoration de
 * Material, car `OutlinedTextField` impose 56 dp. Le texte d'invite disparaît dès la
 * première lettre.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier,
    maxLines: Int,
    keyboard: FieldKeyboard,
    decoration: FieldDecoration,
) {
    val interactions = remember { MutableInteractionSource() }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = CompactHeight),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard.type, imeAction = keyboard.action),
        keyboardActions = KeyboardActions(
            onSend = { keyboard.onAction() },
            onDone = { keyboard.onAction() },
            onGo = { keyboard.onAction() },
        ),
        maxLines = maxLines,
        interactionSource = interactions,
        decorationBox = { field ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = value.text,
                innerTextField = field,
                enabled = true,
                singleLine = maxLines == 1,
                visualTransformation = decoration.visualTransformation,
                interactionSource = interactions,
                placeholder = { Text(text = decoration.hint, color = decoration.hintColor) },
                trailingIcon = decoration.trailingIcon,
                contentPadding = PaddingValues(horizontal = CompactPadding, vertical = CompactPadding),
                container = {
                    OutlinedTextFieldDefaults.Container(
                        enabled = true,
                        isError = false,
                        interactionSource = interactions,
                        // Un fond et non un simple contour : sur la barre du bas, un
                        // contour seul passait inapercu.
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        shape = RoundedCornerShape(Radius.field),
                    )
                },
            )
        },
    )
}

/** Le clavier demandé et sa touche d'action. */
@Immutable
private data class FieldKeyboard(val type: KeyboardType, val action: ImeAction, val onAction: () -> Unit)

/** Ce qui habille un champ compact. */
@Immutable
private data class FieldDecoration(
    val hint: String,
    val hintColor: Color,
    val visualTransformation: VisualTransformation,
    val trailingIcon: (@Composable () -> Unit)?,
)

/** Huit dp sous le plancher de Material, et toujours au-dessus de la cible tactile. */
private val CompactHeight: Dp = 48.dp

private val CompactPadding: Dp = 12.dp

/**
 * Le contour en pointillés d'une valeur estimée, tracé par-dessus celui
 * d'`OutlinedTextField`, qui ne se remplace pas. Plus épais, pour ne pas passer pour un
 * défaut de rendu.
 */
private fun Modifier.dashedOutline(color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = DashedStroke.toPx()
    val inset = stroke / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(Radius.field.toPx()),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashOn.toPx(), DashOff.toPx())),
        ),
    )
}

private val DashedStroke: Dp = 1.5.dp
private val DashOn: Dp = 3.dp
private val DashOff: Dp = 2.dp

/**
 * Des chiffres et au plus un séparateur décimal : certains claviers laissent passer
 * « 12,5,3 ».
 */
fun String.isNumberField(): Boolean =
    all { it.isDigit() || it in DECIMAL_SEPARATORS } && count { it in DECIMAL_SEPARATORS } <= 1

/**
 * Des chiffres seulement : les six valeurs sont des grammes entiers (une décimale
 * promettrait une précision que la source ne tient pas). [WholeNumberField] dit pourquoi
 * une virgule est refusée.
 */
fun String.isWholeNumberField(): Boolean = all { it.isDigit() }

/**
 * Tout sauf un retour à la ligne, même quand le champ en montre deux : un nom coupé
 * finirait dans le journal et la recherche.
 */
fun String.isSingleLine(): Boolean = none { it == '\n' }

private const val DECIMAL_SEPARATORS = ",."
