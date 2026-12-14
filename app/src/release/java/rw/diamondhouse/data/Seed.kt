package rw.diamondhouse.data

import rw.diamondhouse.domain.Records
import java.time.LocalDate

/** Release builds start empty and use the real date. Sample data exists only in debug builds. */
object Seed {
    val today: LocalDate? = null
    fun records(): Records? = null
}
