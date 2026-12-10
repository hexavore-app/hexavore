package app.hexavore.domain.ai

/**
 * Une clé d'API qui refuse de s'imprimer : `toString()` rend `***`, pour qu'aucun log ni
 * rapport de plantage ne la contienne. Seul l'en-tête HTTP lit [value].
 *
 * Une `value class` ne traverse pas Dagger (nom de `@Provides` invalide) : elle arrive par
 * [AiSettings] à l'appel.
 */
@JvmInline
value class ApiKey(val value: String) {
    override fun toString(): String = "***"
}

/**
 * Ce qu'il faut pour appeler : fournisseur, clé, modèle et adresse. [baseUrl] est ici parce
 * que l'utilisateur peut la changer (relais, modèle local).
 */
data class AiConfiguration(
    val provider: AiProvider,
    val apiKey: ApiKey,
    val model: String,
    val baseUrl: String,
    /**
     * Le fournisseur sait-il appeler des outils ? Calculé une fois ici ; ce n'est pas un
     * réglage.
     */
    val deepAnalysis: Boolean = false,
)
