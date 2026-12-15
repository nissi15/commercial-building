package rw.diamondhouse.domain

/** Room labels, as written on the building: "A1", "B3(p)", "C10-11(p)". */
object Rooms {
    /** "a1" → "A1", "D4 (P)" → "D4(p)". The (p) stays small, as in the manager's list. */
    fun tidy(code: String): String =
        code.trim().uppercase().replace(Regex("\\s+"), " ").replace(Regex("\\s*\\(P\\)"), "(p)")

    /** "A1, a2" → [A1, A2]. */
    fun split(text: String): List<String> = text.split(',', ';').map(::tidy).filter { it.isNotEmpty() }.distinctBy(::key)

    /** The same for every way of writing one room: "A4", "A04" and "a 4". Only for comparing, never shown. */
    fun key(code: String): String = tidy(code).replace(" ", "").replace(Regex("(?<!\\d)0+(?=\\d)"), "")

    /** The way [code] is already written in [known], or [code] itself if it is a new room. */
    fun asWritten(code: String, known: Collection<String>): String =
        tidy(code).let { room -> if (room in known) room else known.firstOrNull { key(it) == key(room) } ?: room }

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
