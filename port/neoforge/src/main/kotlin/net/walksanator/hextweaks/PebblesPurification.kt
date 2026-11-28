package net.walksanator.hextweaks

import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import net.minecraft.network.chat.Component
import kotlin.math.roundToInt

internal object PebblesPurification : ConstMediaAction {
    override val argc = 1
    // Count the returned list and its enclosing serialized collection below the codec limit.
    private const val MAX_LENGTH = IotaType.MAX_SERIALIZATION_TOTAL - 3

    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val input = args[0]
        val number = (input as? DoubleIota)?.double
        if (number == null || !number.isFinite()) throw invalid(input)
        val size = number.roundToInt()
        if (size !in 0..MAX_LENGTH) throw invalid(input)
        return listOf(ListIota(List(size) { DoubleIota(it.toDouble()) }))
    }

    private fun invalid(input: Iota) =
        MishapInvalidIota(input, 0, Component.translatable("hextweaks.mishap.iterator_range", MAX_LENGTH))
}
