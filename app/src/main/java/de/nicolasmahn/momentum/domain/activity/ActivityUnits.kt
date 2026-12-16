package de.nicolasmahn.momentum.domain.activity

/**
 * The unit a route's distance, its speed and its time per distance are said in. A route is stored
 * as the points it went through, so changing the unit converts nothing: every route, old or new,
 * is measured in the one chosen now.
 */
enum class DistanceUnit(val storageId: String, val meters: Double) {
    Kilometers("km", 1_000.0),
    Miles("mi", 1_609.344),
    ;

    companion object {
        fun fromStorageId(id: String): DistanceUnit? = entries.firstOrNull { it.storageId == id }
    }
}

/**
 * The unit a routine's weights are said in. It is a word beside the numbers and nothing more: a
 * weight is stored as the number the person typed, so changing the unit converts nothing, as a
 * measurement's unit does not either. Code that names a weight "kg" names that number.
 */
enum class WeightUnit(val storageId: String) {
    Kilograms("kg"),
    Pounds("lb"),
    ;

    companion object {
        fun fromStorageId(id: String): WeightUnit? = entries.firstOrNull { it.storageId == id }
    }
}
