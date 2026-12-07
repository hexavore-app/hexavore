package app.hexavore.feature.weight

import app.hexavore.domain.usecase.ObserveHeight
import app.hexavore.domain.usecase.ObserveUnitSystem
import javax.inject.Inject

/** Ce que le journal lit du profil : les unités, et la taille pour juger une pesée. */
internal class ProfileReadings @Inject constructor(val units: ObserveUnitSystem, val height: ObserveHeight)
