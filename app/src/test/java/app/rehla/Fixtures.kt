package app.rehla

import kotlinx.serialization.json.Json

object Fixtures {
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }
    fun read(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResourceAsStream(name)) { "Missing fixture $name" }.bufferedReader().readText()
}
