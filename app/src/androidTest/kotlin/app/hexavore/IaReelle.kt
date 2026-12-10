package app.hexavore

/**
 * Un test qui appelle **vraiment** un fournisseur d'IA.
 *
 * Écarté du tour d'écrans, et lancé seul avec `-Pia` (voir `app/build.gradle.kts`) :
 * il dépend du réseau, d'une clé posée dans `.env`, et consomme son quota.
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class IaReelle
