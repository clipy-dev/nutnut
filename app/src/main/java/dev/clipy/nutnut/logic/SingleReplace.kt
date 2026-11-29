package dev.clipy.nutnut.logic

sealed interface ReplaceResult {
    data class Ok(val text: String) : ReplaceResult
    data object EmptyOld : ReplaceResult
    data object NotFound : ReplaceResult
    data object Ambiguous : ReplaceResult
}

/** Replaces [old] with [new] only when [old] occurs exactly once. */
fun applySingleReplace(text: String, old: String, new: String): ReplaceResult {
    if (old.isEmpty()) return ReplaceResult.EmptyOld
    val first = text.indexOf(old)
    if (first < 0) return ReplaceResult.NotFound
    val second = text.indexOf(old, first + old.length)
    if (second >= 0) return ReplaceResult.Ambiguous
    val updated = text.substring(0, first) + new + text.substring(first + old.length)
    return ReplaceResult.Ok(updated)
}
