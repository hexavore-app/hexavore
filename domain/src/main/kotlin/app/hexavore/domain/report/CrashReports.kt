package app.hexavore.domain.report

/**
 * Ce qu'un plantage laisse derrière lui. Sur le moment, on écrit seulement la trace ; la
 * proposition d'envoi vient au lancement suivant, quand l'application est entière. Une
 * trace ne contient aucune donnée du journal, et le rapport se lit avant l'envoi.
 */
interface CrashReports {
    /** La trace du dernier plantage seulement, ou `null`. */
    suspend fun pending(): String?

    /** Oublie ce qui attend, que le rapport soit envoyé ou refusé. */
    suspend fun clear()
}
