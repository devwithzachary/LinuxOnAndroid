package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

enum class TerminalSplitMode {
    NONE,
    HORIZONTAL,
    VERTICAL
}

internal fun defaultSplitModeForWidth(isMediumOrExpanded: Boolean): TerminalSplitMode =
    if (isMediumOrExpanded) TerminalSplitMode.HORIZONTAL else TerminalSplitMode.VERTICAL

internal fun adjustSplitRatio(
    currentRatio: Float,
    dragDeltaPx: Float,
    containerSizePx: Float
): Float {
    if (containerSizePx <= 0f) return currentRatio.coerceIn(0.25f, 0.75f)
    return (currentRatio + dragDeltaPx / containerSizePx).coerceIn(0.25f, 0.75f)
}

internal fun reconcileSplitSessions(
    sessionIds: List<String>,
    primaryId: String?,
    secondaryId: String?,
    activeId: String?
): Pair<String?, String?> {
    if (sessionIds.isEmpty()) return Pair(null, null)
    val resolvedPrimary = primaryId?.takeIf { it in sessionIds }
        ?: activeId?.takeIf { it in sessionIds }
        ?: sessionIds.first()
    val resolvedSecondary = secondaryId?.takeIf { it in sessionIds && it != resolvedPrimary }
        ?: sessionIds.firstOrNull { it != resolvedPrimary }
    return Pair(resolvedPrimary, resolvedSecondary)
}
