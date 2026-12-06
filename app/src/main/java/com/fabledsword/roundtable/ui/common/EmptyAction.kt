package com.fabledsword.roundtable.ui.common

/** The one thing an empty page offers to do next. */
class EmptyAction(val label: String, val onClick: () -> Unit)

/** The next step after a failed load: try it again. */
fun retryAction(onRetry: () -> Unit) = EmptyAction("Try again", onRetry)
