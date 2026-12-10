package app.hexavore.integration.reports

import androidx.core.content.FileProvider

/**
 * Le fournisseur de ce module, dans sa propre classe : `:feature:capture` déclare déjà
 * `FileProvider`, et la fusion des manifestes refuse deux fois le même nom. Celui-ci ne
 * partage que les fichiers d'un rapport.
 */
internal class ReportFiles : FileProvider()
