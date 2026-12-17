package app.riderhealth.engine

/** Nutrients in a food, a meal or a whole day. */
data class Nutrients(
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val sugarG: Double = 0.0,
    val saltG: Double = 0.0,
) {
    operator fun plus(o: Nutrients) = Nutrients(
        kcal + o.kcal, proteinG + o.proteinG, carbsG + o.carbsG,
        fatG + o.fatG, sugarG + o.sugarG, saltG + o.saltG,
    )

    operator fun times(factor: Double) = Nutrients(
        kcal * factor, proteinG * factor, carbsG * factor,
        fatG * factor, sugarG * factor, saltG * factor,
    )

    companion object {
        val ZERO = Nutrients()
        fun sum(items: Iterable<Nutrients>) = items.fold(ZERO) { acc, n -> acc + n }
    }
}

/** A low-to-high range. Targets are always shown as a range, never one exact number. */
data class Range(val low: Double, val high: Double) {
    init { require(low <= high) { "low must not be above high" } }
    val middle: Double get() = (low + high) / 2.0
    operator fun contains(value: Double) = value in low..high
}
