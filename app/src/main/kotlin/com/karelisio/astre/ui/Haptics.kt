package com.karelisio.astre.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/** « Vibrations de l'interface », dans les réglages. */
internal var vibrate = true

/** Tous les retours haptiques de l'appli passent par ici. `effect` : une constante de [HapticFeedbackConstants]. */
internal fun View.feel(effect: Int) {
    if (vibrate) performHapticFeedback(effect)
}

/** Un interrupteur qui bascule. */
internal fun View.feelToggle(on: Boolean) = feel(
    // Android 13 ne connaît pas encore ces deux retours.
    if (Build.VERSION.SDK_INT < 34) HapticFeedbackConstants.CONTEXT_CLICK
    else if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF,
)
