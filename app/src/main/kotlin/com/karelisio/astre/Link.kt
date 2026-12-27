package com.karelisio.astre

import android.content.Context
import android.content.Intent
import com.karelisio.astre.astro.Orbit
import com.karelisio.astre.astro.SolarBody
import com.karelisio.astre.astro.Target
import kotlin.math.abs

private const val WHAT = "voir"
private const val INDEX = "rang"
private const val TIME = "heure"

/** Ce qu'une notification ou le widget demande d'ouvrir. */
sealed interface Link {
    data object Tonight : Link

    /** Le choix du lieu. */
    data object Place : Link

    /** Le ciel à cet instant, tourné vers cet astre s'il y en a un. */
    class Visit(val target: Target?, val epochMillis: Long) : Link
}

internal fun Link.intent(context: Context): Intent {
    val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    if (this !is Link.Visit) return intent.putExtra(WHAT, if (this == Link.Place) "lieu" else "soir")
    val what = when (target) {
        is Target.Body -> "corps"
        is Target.Star -> "etoile"
        is Target.Figure -> "constellation"
        Target.Iss -> "iss"
        null -> "ciel"
    }
    return intent.putExtra(WHAT, what).putExtra(INDEX, target?.index ?: 0).putExtra(TIME, epochMillis)
}

/** Ce que demande cette intention, une seule fois. N'importe quelle appli peut en envoyer : une date ou un astre absurde est ignoré. */
internal fun Intent.takeLink(): Link? {
    val what = getStringExtra(WHAT) ?: return null
    val index = getIntExtra(INDEX, 0)
    val time = getLongExtra(TIME, 0)
    for (extra in listOf(WHAT, INDEX, TIME)) removeExtra(extra)
    if (what == "soir") return Link.Tonight
    if (what == "lieu") return Link.Place
    if (abs(time - System.currentTimeMillis()) > Orbit.VALID || index < 0) return null
    return Link.Visit(
        when (what) {
            "corps" -> Target.Body(SolarBody.entries.getOrNull(index) ?: return null)
            "etoile" -> Target.Star(index)
            "constellation" -> Target.Figure(index)
            "iss" -> Target.Iss
            "ciel" -> null
            else -> return null
        },
        time,
    )
}
