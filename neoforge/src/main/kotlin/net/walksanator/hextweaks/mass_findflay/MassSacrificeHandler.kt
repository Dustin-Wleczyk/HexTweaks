package net.walksanator.hextweaks.mass_findflay

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks

fun interface MassSacrificeHandler {
    fun call(sacrifices: List<Entity>, position: BlockPos, points: Int, env: CastingEnvironment): Boolean
}

internal fun registerSlipwayHandlers(handlers: MutableMap<Int, MassSacrificeHandler>) {
    val slipwayId = Identifier.fromNamespaceAndPath("hexal", "slipway")
    fun slipway(): Block? = BuiltInRegistries.BLOCK.getOptional(slipwayId).orElse(null)

    handlers[80] = MassSacrificeHandler { _, pos, _, env ->
        val block = slipway()
        block != null && env.world.getBlockState(pos).isAir && env.world.setBlockAndUpdate(pos, block.defaultBlockState())
    }
    handlers[16] = MassSacrificeHandler { _, pos, _, env ->
        val block = slipway()
        block != null && env.world.getBlockState(pos).`is`(block) &&
            env.world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
    }
}
