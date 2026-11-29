package gondola.lyrics.model.validate

import gondola.lyrics.model.common.Diagnostic

/**
 * Compares stored diagnostic codes directly so their cross-binding contract stays visible.
 */
internal fun List<Diagnostic>.asPairs(): List<Pair<String, String>> {
    return map { it.path to it.code.value }
}
