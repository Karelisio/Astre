package com.karelisio.astre.astro

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Rayon de la Terre de WGS-72, en km : les éléments publiés sont ajustés avec lui, WGS-84 les fausserait. */
private const val RADIUS = 6378.135
private const val J2 = .001082616
private const val J4 = -.00000165597
private const val J3_OVER_J2 = -.00000253881 / J2
private val Xke = 60 / sqrt(RADIUS * RADIUS * RADIUS / 398600.8)

/**
 * SGP4 : où est un satellite en orbite basse, d'après ses éléments orbitaux publiés. Porté de python-sgp4 (Brandon Rhodes, licence
 * MIT), lui-même traduit du code de David Vallado (AIAA 2006-6753), dont les noms sont gardés pour comparer. Sans le modèle de
 * l'espace profond : une période de 225 minutes ou plus est refusée.
 *
 * Angles en radians, `motion` en radians par minute (moyen mouvement de Kozai), `drag` : le terme B*.
 */
class Sgp4(motion: Double, private val ecco: Double, private val inclo: Double, private val nodeo: Double, private val argpo: Double, private val mo: Double, private val drag: Double) {
    private val no: Double // moyen mouvement de Brouwer
    private val con41: Double
    private val x1mth2: Double
    private val x7thm1: Double
    private val eta: Double
    private val cc1: Double
    private val cc4: Double
    private val cc5: Double
    private val mdot: Double
    private val argpdot: Double
    private val nodedot: Double
    private val omgcof: Double
    private val xmcof: Double
    private val nodecf: Double
    private val xlcof: Double
    private val aycof: Double
    private val delmo: Double

    /** Vrai pour un périgée sous 220 km : les termes suivants du freinage sont alors ignorés. */
    private val isimp: Boolean
    private val d2: Double
    private val d3: Double
    private val d4: Double
    private val t3cof: Double
    private val t4cof: Double
    private val t5cof: Double

    init {
        val eccsq = ecco * ecco
        val omeosq = 1 - eccsq
        val rteosq = sqrt(omeosq)
        val cosio = cos(inclo)
        val cosio2 = cosio * cosio
        val sinio = sin(inclo)
        val ak = (Xke / motion).pow(2 / 3.0)
        val d1 = .75 * J2 * (3 * cosio2 - 1) / (rteosq * omeosq)
        var del = d1 / (ak * ak)
        val adel = ak * (1 - del * del - del * (1 / 3.0 + 134 * del * del / 81))
        del = d1 / (adel * adel)
        no = motion / (1 + del)
        require(2 * PI / no < 225) { "Orbite trop haute pour ce modèle" }
        val ao = (Xke / no).pow(2 / 3.0)
        val con42 = 1 - 5 * cosio2
        con41 = -con42 - cosio2 - cosio2
        val rp = ao * (1 - ecco)
        isimp = rp < 220 / RADIUS + 1

        val perige = (rp - 1) * RADIUS
        val low = if (perige >= 156) 78.0 else if (perige < 98) 20.0 else perige - 78
        val sfour = low / RADIUS + 1
        val qzms24 = ((120 - low) / RADIUS).pow(4)
        val pinvsq = 1 / (ao * omeosq * ao * omeosq)
        val tsi = 1 / (ao - sfour)
        eta = ao * ecco * tsi
        val etasq = eta * eta
        val eeta = ecco * eta
        val psisq = abs(1 - etasq)
        val coef = qzms24 * tsi.pow(4)
        val coef1 = coef / psisq.pow(3.5)
        val cc2 = coef1 * no * (ao * (1 + 1.5 * etasq + eeta * (4 + etasq)) + .375 * J2 * tsi / psisq * con41 * (8 + 3 * etasq * (8 + etasq)))
        cc1 = drag * cc2
        val cc3 = if (ecco > 1e-4) -2 * coef * tsi * J3_OVER_J2 * no * sinio / ecco else 0.0
        x1mth2 = 1 - cosio2
        cc4 = 2 * no * coef1 * ao * omeosq * (
            eta * (2 + .5 * etasq) + ecco * (.5 + 2 * etasq) - J2 * tsi / (ao * psisq) * (
                -3 * con41 * (1 - 2 * eeta + etasq * (1.5 - .5 * eeta)) + .75 * x1mth2 * (2 * etasq - eeta * (1 + etasq)) * cos(2 * argpo)
                )
            )
        cc5 = 2 * coef1 * ao * omeosq * (1 + 2.75 * (etasq + eeta) + eeta * etasq)
        val cosio4 = cosio2 * cosio2
        val temp1 = 1.5 * J2 * pinvsq * no
        val temp2 = .5 * temp1 * J2 * pinvsq
        val temp3 = -.46875 * J4 * pinvsq * pinvsq * no
        mdot = no + .5 * temp1 * rteosq * con41 + .0625 * temp2 * rteosq * (13 - 78 * cosio2 + 137 * cosio4)
        argpdot = -.5 * temp1 * con42 + .0625 * temp2 * (7 - 114 * cosio2 + 395 * cosio4) + temp3 * (3 - 36 * cosio2 + 49 * cosio4)
        val xhdot1 = -temp1 * cosio
        nodedot = xhdot1 + (.5 * temp2 * (4 - 19 * cosio2) + 2 * temp3 * (3 - 7 * cosio2)) * cosio
        omgcof = drag * cc3 * cos(argpo)
        xmcof = if (ecco > 1e-4) -2 / 3.0 * coef * drag / eeta else 0.0
        nodecf = 3.5 * omeosq * xhdot1 * cc1
        // Une orbite inclinée à 180° ferait diviser par zéro.
        xlcof = -.25 * J3_OVER_J2 * sinio * (3 + 5 * cosio) / (1 + cosio).coerceAtLeast(1.5e-12)
        aycof = -.5 * J3_OVER_J2 * sinio
        delmo = cube(1 + eta * cos(mo))
        x7thm1 = 7 * cosio2 - 1

        val cc1sq = cc1 * cc1
        d2 = 4 * ao * tsi * cc1sq
        val temp = d2 * tsi * cc1 / 3
        d3 = (17 * ao + sfour) * temp
        d4 = .5 * temp * ao * tsi * (221 * ao + 31 * sfour) * cc1
        t3cof = d2 + 2 * cc1sq
        t4cof = .25 * (3 * d3 + cc1 * (12 * d2 + 10 * cc1sq))
        t5cof = .2 * (3 * d4 + 12 * cc1 * d3 + 6 * d2 * d2 + 15 * cc1sq * (2 * d2 + cc1sq))
    }

    /**
     * Position `t` minutes après l'époque des éléments, en km, dans `out` : repère TEME, centré sur la Terre, équateur et équinoxe
     * de la date. Faux si le modèle ne vaut plus rien : satellite retombé, orbite impossible. Sans allocation, utilisable de
     * plusieurs fils à la fois.
     */
    fun position(t: Double, out: DoubleArray): Boolean {
        val xmdf = mo + mdot * t
        val t2 = t * t
        var argpm = argpo + argpdot * t
        var mm = xmdf
        val nodem = nodeo + nodedot * t + nodecf * t2
        var tempa = 1 - cc1 * t
        var tempe = drag * cc4 * t
        var templ = 1.5 * cc1 * t2
        if (!isimp) {
            val temp = omgcof * t + xmcof * (cube(1 + eta * cos(xmdf)) - delmo)
            mm += temp
            argpm -= temp
            val t3 = t2 * t
            val t4 = t3 * t
            tempa -= d2 * t2 + d3 * t3 + d4 * t4
            tempe += drag * cc5 * (sin(mm) - sin(mo))
            templ += t3cof * t3 + t4 * (t4cof + t * t5cof)
        }
        val am = (Xke / no).pow(2 / 3.0) * tempa * tempa
        var em = ecco - tempe
        if (em >= 1 || em < -.001) return false
        em = em.coerceAtLeast(1e-6)
        mm += no * templ

        // Équation de Kepler, avec les termes à longue période.
        val axnl = em * cos(argpm)
        val temp = 1 / (am * (1 - em * em))
        val aynl = em * sin(argpm) + temp * aycof
        val u = (mm + argpm + temp * xlcof * axnl).mod(2 * PI)
        var eo1 = u
        var sineo1 = 0.0
        var coseo1 = 0.0
        for (i in 0 until 10) {
            sineo1 = sin(eo1)
            coseo1 = cos(eo1)
            val step = ((u - aynl * coseo1 + axnl * sineo1 - eo1) / (1 - coseo1 * axnl - sineo1 * aynl)).coerceIn(-.95, .95)
            eo1 += step
            if (abs(step) < 1e-12) break
        }

        // Termes à courte période.
        val ecose = axnl * coseo1 + aynl * sineo1
        val esine = axnl * sineo1 - aynl * coseo1
        val el2 = axnl * axnl + aynl * aynl
        val pl = am * (1 - el2)
        if (pl < 0) return false
        val rl = am * (1 - ecose)
        val betal = sqrt(1 - el2)
        val turn = esine / (1 + betal)
        val sinu = am / rl * (sineo1 - aynl - axnl * turn)
        val cosu = am / rl * (coseo1 - axnl + aynl * turn)
        val sin2u = 2 * cosu * sinu
        val cos2u = 1 - 2 * sinu * sinu
        val temp1 = .5 * J2 / pl
        val temp2 = temp1 / pl
        val cosip = cos(inclo)
        val mrt = rl * (1 - 1.5 * temp2 * betal * con41) + .5 * temp1 * x1mth2 * cos2u
        val su = atan2(sinu, cosu) - .25 * temp2 * x7thm1 * sin2u
        val xnode = nodem + 1.5 * temp2 * cosip * sin2u
        val xinc = inclo + 1.5 * temp2 * cosip * sin(inclo) * cos2u
        val r = mrt * RADIUS
        out[0] = r * (cos(xnode) * cos(su) - sin(xnode) * cos(xinc) * sin(su))
        out[1] = r * (sin(xnode) * cos(su) + cos(xnode) * cos(xinc) * sin(su))
        out[2] = r * sin(xinc) * sin(su)
        return mrt >= 1
    }

    private fun cube(x: Double) = x * x * x
}
