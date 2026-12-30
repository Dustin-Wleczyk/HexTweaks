package net.walksanator.hextweaks

import at.petrak.hexcasting.api.misc.MediaConstants
import kotlin.math.pow

internal object ScrollCost {
    fun reroll(uses: Int): Long = (MediaConstants.DUST_UNIT * 100 * 1.25.pow(uses)).toLong()
}
