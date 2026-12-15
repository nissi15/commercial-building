package rw.diamondhouse.domain

/** Room labels, as written on the building: "A1", "B3(p)", "C10-11(p)". */
object Rooms {
    /** "a1" → "A1", "D4 (P)" → "D4(p)". The (p) stays small, as in the manager's list. */
    fun tidy(code: String): String =
        code.trim().uppercase().replace(Regex("\\s+"), " ").replace(Regex("\\s*\\(P\\)"), "(p)")

    /** "A1, a2" → [A1, A2]. */
    fun split(text: String): List<String> = text.split(',', ';').map(::tidy).filter { it.isNotEmpty() }.distinct()

    /** A2 comes before A10. */
    val order: Comparator<String> = Comparator { a, b ->
        val x = parts(a)
        val y = parts(b)
        for (i in 0 until minOf(x.size, y.size)) {
            val m = x[i].toLongOrNull()
            val n = y[i].toLongOrNull()
            val c = if (m != null && n != null) m.compareTo(n) else x[i].compareTo(y[i], ignoreCase = true)
            if (c != 0) return@Comparator c
        }
        if (x.size != y.size) x.size - y.size else a.compareTo(b)
    }

    private val piece = Regex("\\d{1,18}|\\D+")
    private fun parts(code: String) = piece.findAll(code).map { it.value }.toList()
}
