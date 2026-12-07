package com.example.s24.weather

private val NUMBER = Regex("""^[-−]?\d{1,3}$""")
private val TEMPERATURE = Regex("""^[-−]?\d{1,3}\s*°\s*[CF]?$""")

/**
 * Picks the weather out of the widget's texts, given as (view name, text) in screen order.
 * OnePlus Weather puts the number in `tv_temp` and the degree sign in `tv_temp_unit`; as a
 * fallback, any text that is a whole temperature such as "25°" is taken. The condition is the
 * text of a view whose name says so, if the widget has one.
 */
fun parse(texts: List<Pair<String, String>>): Weather? {
    val byName = texts.toMap()
    val number = byName["tv_temp"]?.trim()?.takeIf { NUMBER.matches(it) }
    val temperature = if (number != null) {
        number + (byName["tv_temp_unit"]?.trim()?.takeIf { it.startsWith("°") } ?: "°")
    } else {
        texts.map { it.second.trim() }.firstOrNull { TEMPERATURE.matches(it) }?.replace(" ", "") ?: return null
    }.replace('−', '-')
    val condition = texts.firstOrNull { (name, text) ->
        ("desc" in name || "condition" in name || "weather_type" in name || "type" in name) &&
            text.any { it.isLetter() } && text.none { it.isDigit() }
    }?.second
    return Weather(withUnit(temperature), condition, sky = null)
}

/** Always shown with its unit, as in "25°C"; OnePlus Weather leaves the C off. */
private fun withUnit(temperature: String) = if (temperature.endsWith("°")) "${temperature}C" else temperature
