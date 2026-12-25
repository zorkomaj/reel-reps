package com.example.reel_reps.core.game

/** Every number of the game. Lists by outcome run BELOW, MATCHED, BEAT, RECORD; lists by rarity run COMMON to ABYSSAL. */
data class GameConfig(
    val castingSets: Int = 3,
    val dailyCatches: Int = 12,
    val bite: List<Double> = listOf(.15, .22, .30, .60),
    val biteBase: Double = .4,
    val bitePerSkill: Double = .04,
    val biteSkillMax: Double = 1.5,
    val weight: List<Double> = listOf(99.0, .30, .20, .20, .25, .35),
    /** By rarity, then by outcome. */
    val outcomeFactor: List<List<Double>> = listOf(
        listOf(1.0, 1.0, 1.0, 1.0),
        listOf(1.0, 1.1, 1.25, 1.4),
        listOf(1.0, 1.15, 1.5, 2.0),
        listOf(1.0, 1.2, 1.6, 2.5),
        listOf(1.0, 1.2, 1.7, 4.0),
        listOf(1.0, 1.2, 1.7, 4.0),
    ),
    val skillFactor: Double = .4,
    val skillFactorCap: Int = 25,
    val baitFactor: Double = 1.25,
    val completeFactor: Double = .2,
    val uncaughtWeight: Double = 3.0,
    val uncaughtGrowth: Double = 120.0,
    val missingStampWeight: Double = 3.0,
    val epicSkill: Int = 10,
    val legendaryWeeks: Int = 6,
    val abyssalSkill: Int = 15,
    val abyssalWeeks: Int = 12,
    /** Needed in all seven home waters. */
    val hiddenSkill: Int = 10,
    val hiddenChance: Double = .10,
    val shinyBase: Double = .02,
    val shinyPerWeek: Double = .02,
    val shinyWeeksMax: Double = .25,
    val shinyCreep: Double = .01,
    val shinyMax: Double = .5,
    val trophyFrom: Double = .95,
    val trophyBase: Double = .05,
    val trophyCreep: Double = .03,
    val trophyMax: Double = .6,
    val trophyOutcome: List<Double> = listOf(.8, 1.0, 1.2, 1.5),
    val sizeShift: List<Double> = listOf(.9, 1.0, 1.2, 1.5),
    val fullRestBonus: Double = .02,
    /** Equals `Xp.forOutcome`. */
    val setXp: List<Int> = listOf(10, 15, 20, 35),
    /** Level L starts at levelStep × L × (L − 1) xp. */
    val levelStep: Int = 60,
    val weekSets: Int = 3,
    val weekActiveDays: Int = 4,
    val activeDaySteps: Int = 5_000,
    val weekLoss: Int = 2,
    val stepsPerXp: Int = 200,
    val stepsPerBait: Int = 2_000,
    val baitPerDay: Int = 5,
    val stepsPerCast: Int = 4_000,
    val seaCastsPerDay: Int = 2,
    val catchUpDays: Int = 7,
    val averageDays: Int = 28,
    val tankStart: Int = 4,
    val tankSpeciesPerPlace: Int = 15,
    val tankMax: Int = 24,
) {
    companion object {
        val Default = GameConfig()
    }
}
