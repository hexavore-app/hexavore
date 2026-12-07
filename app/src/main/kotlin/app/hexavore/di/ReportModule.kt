package app.hexavore.di

import app.hexavore.domain.report.CrashReports
import app.hexavore.domain.report.ReportSender
import app.hexavore.domain.usecase.ReportAnalysis
import app.hexavore.domain.usecase.ReportCrash
import app.hexavore.integration.reports.FileCrashReports
import app.hexavore.integration.reports.MailReports
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Les rapports par courriel, plantage et proposition d'IA. Rien ne part sans que
 * l'utilisateur appuie sur « envoyer ».
 */
@Module
@InstallIn(SingletonComponent::class)
object ReportModule {
    @Provides
    fun reportSender(mail: MailReports): ReportSender = mail

    @Provides
    fun crashReports(files: FileCrashReports): CrashReports = files

    @Provides
    fun reportCrash(crashes: CrashReports, sender: ReportSender): ReportCrash = ReportCrash(crashes, sender)

    @Provides
    fun reportAnalysis(sender: ReportSender): ReportAnalysis = ReportAnalysis(sender)
}
