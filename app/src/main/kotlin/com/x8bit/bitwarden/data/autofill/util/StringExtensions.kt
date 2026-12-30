package com.x8bit.bitwarden.data.autofill.util

/**
 * Check whether this string contains any of these [terms].
 *
 * @param terms The terms that should be searched for in this [String].
 * @param ignoreCase Whether the comparison should be sensitive to casing.
 */
fun String.containsAnyTerms(
    terms: List<String>,
    ignoreCase: Boolean = true,
): Boolean =
    terms.any {
        this.contains(
            other = it,
            ignoreCase = ignoreCase,
        )
    }

/**
 * Check whether this string matches any of these [expressions].
 */
fun String.matchesAnyExpressions(
    expressions: List<Regex>,
): Boolean =
    expressions.any {
        this.matches(regex = it)
    }

/**
 * Convert this [String] to lowercase and remove all non-alpha characters.
 */
fun String.toLowerCaseAndStripNonAlpha(): String = this
    .lowercase()
    .replace(Regex("[^a-z]"), "")

/**
 * Whether [word] is one of the words of this [String], ignoring case. Words are separated by any
 * non-letter or by a camelCase boundary. Use this for terms so short that a substring match would
 * also find them across two unrelated words.
 */
fun String.containsWord(word: String): Boolean =
    split(WORD_BOUNDARY_REGEX).any { it.equals(other = word, ignoreCase = true) }

/**
 * Whether this [String] names a social security number.
 */
fun String.isSsnHint(): Boolean = containsWord(SUPPORTED_SSN_WORD_HINT) ||
    toLowerCaseAndStripNonAlpha().containsAnyTerms(SUPPORTED_RAW_SSN_HINTS)

private val WORD_BOUNDARY_REGEX: Regex =
    Regex("[^A-Za-z]+|(?<=[a-z])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")

/**
 * Convert this [String] to lowercase and remove all non-alphanumeric characters, keeping digits.
 */
fun String.toLowerCaseAndStripNonAlphanumeric(): String = this
    .lowercase()
    .replace(Regex("[^a-z0-9]"), "")
