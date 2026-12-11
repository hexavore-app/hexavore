package app.hexavore.gradle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Les lignes viennent du `dexdump -d` d'un vrai bundle. */
class ReleaseDexRulesTest {
    @Test
    fun `un bundle sain ne rend rien`() {
        val dump = sequenceOf(
            "148c76: 6e30 b90f 4304   |0001: invoke-virtual {v3, v4, v4}, Landroid/view/Window;.setLayout:(II)V // method@0fb9",
            "148c9e: 1232             |0015: const/4 v2, #int 3 // #3",
            "148ca0: 5902 e206        |0016: iput v2, v0, $LAYOUT_PARAMS;.layoutInDisplayCutoutMode:I // field@06e2",
            "0c68de: d801 0101        |0027: add-int/lit8 v1, v1, #int 1 // #01",
        )

        assertEquals(emptyList<String>(), ReleaseDexRules.inDex(dump))
    }

    @Test
    fun `chaque couleur de barre depreciee est relevee`() {
        val dump = listOf("StatusBarColor", "NavigationBarColor", "NavigationBarDividerColor").asSequence().map {
            "0012ab: 6e20 1234 1000   |0005: invoke-virtual {v0, v1}, Landroid/view/Window;.set$it:(I)V // method@1234"
        }

        assertEquals(3, ReleaseDexRules.inDex(dump).size)
    }

    @Test
    fun `SHORT_EDGES ecrit dans le champ est releve`() {
        val dump = sequenceOf(
            "0c9506: 1213             |0011: const/4 v3, #int 1 // #1",
            "0c9508: 5903 e206        |0012: iput v3, v0, $LAYOUT_PARAMS;.layoutInDisplayCutoutMode:I // field@06e2",
        )

        assertEquals(1, ReleaseDexRules.inDex(dump).size)
    }

    @Test
    fun `une constante 1 sans le champ, ou 10 avant le champ, ne compte pas`() {
        val dump = sequenceOf(
            "0c9506: 1213             |0011: const/4 v3, #int 1 // #1",
            "0c9508: 0132             |0012: move v2, v3",
            "0c950a: 13 02 0a00       |0013: const/16 v2, #int 10 // #a",
            "0c950c: 5902 e206        |0014: iput v2, v0, $LAYOUT_PARAMS;.layoutInDisplayCutoutMode:I // field@06e2",
        )

        assertEquals(emptyList<String>(), ReleaseDexRules.inDex(dump))
    }

    @Test
    fun `EdgeToEdgeApi garde par R8 est releve dans le mapping`() {
        val mapping = sequenceOf(
            "androidx.activity.ComponentActivity -> androidx.activity.ComponentActivity:",
            "androidx.activity.EdgeToEdgeApi29 -> a.b:",
        )

        assertEquals(1, ReleaseDexRules.inMapping(mapping).size)
    }

    private companion object {
        const val LAYOUT_PARAMS = "Landroid/view/WindowManager\$LayoutParams"
    }
}
