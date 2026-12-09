package id.tukangkilat.app.ui.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** ISO date (or instant prefix) to "dd MMM yyyy" in Indonesian; the raw value on failure. */
fun prettyDateId(iso: String): String = runCatching {
    LocalDate.parse(iso.take(10))
        .format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id")))
}.getOrDefault(iso)
