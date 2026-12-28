package app.tarn.core

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Apps that share a first letter, in display order. */
data class Section(val letter: String, val apps: List<AppEntry>)

const val OTHER_SECTION = "#"

private val COMBINING_MARKS = Regex("\\p{M}+")

fun stripMarks(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(COMBINING_MARKS, "")

/**
 * The letter an app is filed under. Accented Latin letters join their base letter (É goes to E).
 * Other scripts keep theirs, because there the mark makes a different letter (Ѓ is not Г).
 */
fun sectionLetter(label: String, locale: Locale = Locale.getDefault()): String {
    val trimmed = label.trimStart()
    if (trimmed.isEmpty()) return OTHER_SECTION
    val first = trimmed.codePointAt(0)
    if (!Character.isLetter(first)) return OTHER_SECTION
    val letter = String(Character.toChars(first))
    val base = if (Character.UnicodeScript.of(first) == Character.UnicodeScript.LATIN) stripMarks(letter) else letter
    // Some letters uppercase to two characters (ß becomes SS); keep only the first.
    val upper = base.uppercase(locale)
    return String(Character.toChars(upper.codePointAt(0)))
}

/** Sorts apps for [locale] and groups them by letter, with digits and symbols last. */
fun buildSections(apps: List<AppEntry>, locale: Locale = Locale.getDefault()): List<Section> {
    val collator = Collator.getInstance(locale)
    return apps
        .groupBy { sectionLetter(it.label, locale) }
        .map { (letter, group) -> Section(letter, group.sortedWith(labelOrder(collator))) }
        .sortedWith(
            compareBy<Section> { it.letter == OTHER_SECTION }
                .then { a, b -> collator.compare(a.letter, b.letter) }
                .thenBy { it.letter },
        )
}

internal fun labelOrder(collator: Collator): Comparator<AppEntry> =
    Comparator<AppEntry> { a, b -> collator.compare(a.label, b.label) }
        .thenBy { it.isWorkProfile }
        .thenBy { it.key }
