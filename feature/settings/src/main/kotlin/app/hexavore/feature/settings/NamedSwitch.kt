package app.hexavore.feature.settings

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.hexavore.core.designsystem.component.rememberHaptics

/**
 * Un interrupteur qui porte le nom de sa ligne : seul, TalkBack ne lisait que « activé »,
 * sans dire quoi.
 */
@Composable
internal fun NamedSwitch(name: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, tag: String) {
    val haptics = rememberHaptics()
    Switch(
        checked = checked,
        onCheckedChange = {
            haptics.tick()
            onCheckedChange(it)
        },
        modifier = Modifier.testTag(tag).semantics { contentDescription = name },
    )
}
