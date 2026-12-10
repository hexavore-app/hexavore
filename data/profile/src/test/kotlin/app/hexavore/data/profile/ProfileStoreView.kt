package app.hexavore.data.profile

import app.hexavore.domain.goal.Goals
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.WeightLog

/**
 * Les trois ports du profil réunis pour un test. Trois délégués : côté mémoire, ce sont
 * trois objets.
 */
class ProfileStoreView(profiles: Profiles, weights: WeightLog, goals: Goals) :
    Profiles by profiles,
    WeightLog by weights,
    Goals by goals
