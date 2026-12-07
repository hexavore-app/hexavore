package app.hexavore.domain.usecase

import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.ContentLanguages

/**
 * Les décors de ce module sont en français (libellés de l'ANSES) : une autre langue
 * retirerait les mauvais articles. Une lambda, car `:domain` ne dépend pas de
 * `:core:testing`.
 */
internal val FRANCAIS = ContentLanguages { ContentLanguage.FRENCH }
