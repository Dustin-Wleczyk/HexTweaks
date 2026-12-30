package net.walksanator.hextweaks

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.getPositiveDouble
import at.petrak.hexcasting.api.casting.getPositiveDoubleUnderInclusive
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.misc.MediaConstants
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity

internal object NadirOfNausea : SpellAction {
    override val argc = 3

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = args.getLivingEntityButNotArmorStand(env.world, 0, argc)
        val duration = args.getPositiveDouble(1, argc)
        val potency = args.getPositiveDoubleUnderInclusive(2, 127.0, argc)
        env.assertEntityInRange(target)
        val cost = ((MediaConstants.DUST_UNIT / 4) * duration * (potency * potency)).toLong()
        return SpellAction.Result(
            Nausea(target, duration, potency),
            cost,
            listOf(ParticleSpray.cloud(target.position().add(0.0, target.eyeHeight / 2.0, 0.0), 1.0)),
        )
    }

    private class Nausea(val target: LivingEntity, val seconds: Double, val potency: Double) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (seconds > 1.0 / 20.0) {
                val amplifier = potency.toInt() - 1
                target.addEffect(MobEffectInstance(MobEffects.NAUSEA, (seconds * 20).toInt(), amplifier))
            }
        }
    }
}
