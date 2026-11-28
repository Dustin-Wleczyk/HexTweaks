package net.walksanator.hextweaks

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.LivingEntity

internal object SuspiciousGlyph : SpellAction {
    override val argc = 0
    private val damage = ResourceKey.create(Registries.DAMAGE_TYPE, HexTweaks.id("suspicious_glyph"))

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val caster = env.castingEntity as? LivingEntity ?: throw MishapBadCaster()
        return SpellAction.Result(Glyph(caster), 0, emptyList())
    }

    private class Glyph(val caster: LivingEntity) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val world = env.world
            if (caster.level() == world && caster.isAlive) {
                caster.hurtServer(world, world.damageSources().source(damage), Float.MAX_VALUE)
            }
        }
    }
}
