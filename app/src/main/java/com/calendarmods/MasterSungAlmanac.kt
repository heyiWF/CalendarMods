package com.calendarmods

/** Offline 每日通胜. Keep only one year of raw rows and split the requested day on demand. */
internal object MasterSungAlmanac {
    private var year = 0
    private var rows = emptyMap<Int, String>()

    /** A missing date falls back to tyme4j. A published day with blank columns is still a record. */
    @Synchronized
    fun lookup(date: PlainDate): Pair<List<String>, List<String>>? {
        if (date.year != year) {
            rows = javaClass.getResourceAsStream("/mastersung/${date.year}.txt")
                ?.bufferedReader()?.useLines { lines ->
                    lines.associateBy { it.substringBefore('|').toInt() }
                }.orEmpty()
            year = date.year
        }
        val row = rows[date.monthValue * 100 + date.dayOfMonth] ?: return null
        val (_, suitable, avoid, verdict) = row.split('|')
        // The site may give a whole-day warning alongside individual activities.
        val warnings = items(avoid)
        return items(suitable) to if (verdict.isEmpty()) warnings else warnings + verdict
    }

    private fun items(field: String) = if (field.isEmpty()) emptyList() else field.split(' ')
}
