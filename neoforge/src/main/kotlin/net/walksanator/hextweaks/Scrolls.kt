package net.walksanator.hextweaks

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.getItemEntity
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.EntityIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.casting.mishaps.MishapBadItem
import at.petrak.hexcasting.api.casting.mishaps.MishapEntityNotFound
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.circle.MishapNoSpellCircle
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.mod.HexTags
import at.petrak.hexcasting.common.casting.PatternRegistryManifest
import at.petrak.hexcasting.common.items.storage.ItemScroll
import at.petrak.hexcasting.common.lib.HexDataComponents
import at.petrak.hexcasting.common.lib.hex.HexActions
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.IntTag
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.npc.villager.Villager
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3

private val grandPatterns = listOf(HexTweaks.actionKey("grand/reroll"), HexTweaks.actionKey("grand/massbrainsweep"))

private fun scrollPattern(world: ServerLevel, key: ResourceKey<ActionRegistryEntry>) =
    if (HexActions.REGISTRY.getTagOrEmpty(HexTags.Actions.PER_WORLD_PATTERN).any { it.unwrapKey().orElse(null) == key })
        PatternRegistryManifest.getCanonicalStrokesPerWorld(key, world.server.overworld())
    else HexActions.REGISTRY.getValue(key)?.prototype()

private fun assignPattern(stack: ItemStack, key: ResourceKey<ActionRegistryEntry>, world: ServerLevel) {
    val pattern = checkNotNull(scrollPattern(world, key)) { "Missing registered scroll pattern for ${key.identifier()}" }
    stack.set(HexDataComponents.ACTION.get(), key)
    stack.set(HexDataComponents.PATTERN.get(), pattern)
}

class CrystallizedScroll(properties: Properties) : ItemScroll(properties.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true), 1) {
    override fun writeable(stack: ItemStack) = false
    override fun canWrite(stack: ItemStack, datum: Iota?) = false
    override fun writeDatum(stack: ItemStack, datum: Iota?) {}
}

internal class CrystallizingBlock(properties: Properties) : Block(properties) {
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        if (level !is ServerLevel || oldState.`is`(this)) return
        val scroll = ItemStack(HexTweaks.SCROLL.get())
        assignPattern(scroll, grandPatterns[level.random.nextInt(grandPatterns.size)], level)
        val center = Vec3.atCenterOf(pos)
        val entity = ItemEntity(level, center.x, center.y, center.z, scroll)
        if (level.addFreshEntity(entity)) {
            if (!level.removeBlock(pos, false)) entity.discard()
        } else level.setBlockAndUpdate(pos, oldState)
    }
}

internal object CraftGrandScroll : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val item = args.getItemEntity(env.world, 0, argc)
        env.assertEntityInRange(item)
        val input = item.item
        if (input.item !is ItemScroll || !input.has(HexDataComponents.ACTION.get()))
            throw MishapBadItem(item, Component.translatable("item.scroll.great"))
        val pos = args.getBlockPos(1, argc)
        env.assertPosInRangeForEditing(pos)
        if (!env.world.getBlockState(pos).`is`(Blocks.BUDDING_AMETHYST))
            throw MishapBadBlock(pos, Blocks.BUDDING_AMETHYST.name)

        val effect = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (item.isRemoved || item.item !== input || !env.isEntityInRange(item) || !env.canEditBlockAt(pos) ||
                    !env.world.getBlockState(pos).`is`(Blocks.BUDDING_AMETHYST)) return
                if (env.world.setBlockAndUpdate(pos, HexTweaks.crystalBlock.get().defaultBlockState()) &&
                    env.world.getBlockState(pos).isAir) item.discard()
            }
        }
        return SpellAction.Result(effect, MediaConstants.CRYSTAL_UNIT * 10, listOf(
            ParticleSpray.burst(item.position(), 2.0, 30), ParticleSpray.cloud(Vec3.atCenterOf(pos), 1.0, 20)))
    }
}

internal object RerollScroll : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val item = args.getItemEntity(env.world, 0, argc)
        env.assertEntityInRange(item)
        val input = item.item
        val action = input.get(HexDataComponents.ACTION.get())
        val oldTag = input.get(DataComponents.CUSTOM_DATA)?.copyTag()
        if (input.item !is ItemScroll || (action == null && !hasLegacyAction(input, oldTag)))
            throw MishapBadItem(item, Component.translatable("item.scroll.great_or_better"))

        val pool = if (input.item is CrystallizedScroll) grandPatterns else {
            val world = env.world.server.overworld()
            HexActions.REGISTRY.getTagOrEmpty(HexTags.Actions.PER_WORLD_PATTERN)
                .mapNotNull { it.unwrapKey().orElse(null) }
                .filter { PatternRegistryManifest.getCanonicalStrokesPerWorld(it, world) != null }
        }
        val uses = input.get(HexTweaks.REROLLS.get()) ?: run {
            val oldCount = oldTag?.get("rerolls") ?: return@run 0
            val count = (oldCount as? IntTag)?.value()
            if (count == null || count < 0) throw MishapBadItem(item, Component.translatable("item.scroll.great_or_better"))
            count
        }
        val effect = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (item.isRemoved || item.item !== input || !env.isEntityInRange(item) || pool.isEmpty()) return
                val output = input.copy()
                assignPattern(output, pool[env.world.random.nextInt(pool.size)], env.world)
                output.set(HexTweaks.REROLLS.get(), if (uses == Int.MAX_VALUE) uses else uses + 1)
                item.item = output
            }
        }
        val cost = ScrollCost.reroll(uses)
        return SpellAction.Result(effect, cost, listOf(ParticleSpray.cloud(item.position(), 2.0, 30)))
    }

    private fun hasLegacyAction(input: ItemStack, tag: CompoundTag?): Boolean {
        val stored = tag?.getString("op_id")?.orElse(null) ?: return false
        val id = Identifier.tryParse(stored) ?: return false
        val action = ResourceKey.create(HexActions.REGISTRY.key(), id)
        return if (input.item is CrystallizedScroll) action in grandPatterns
        else HexActions.REGISTRY.getTagOrEmpty(HexTags.Actions.PER_WORLD_PATTERN).any { it.unwrapKey().orElse(null) == action }
    }
}

internal object MassMindflay : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        if (env !is CircleCastEnv || env.impetus == null) throw MishapNoSpellCircle()
        val sacrifices = args.getList(0, argc)
        val targetIota = args[1]
        val target = when (val datum = targetIota) {
            is Vec3Iota -> datum.vec3.also(env::assertVecInRange)
            is EntityIota -> (datum.getEntity(env.world) ?: throw MishapEntityNotFound.of(datum))
                .also { env.assertEntityInRange(it) }.position()
            else -> throw MishapInvalidIota(datum, 0, Component.translatable("iota.vec3_or_entity"))
        }
        val targets = sacrifices.mapNotNull { (it as? EntityIota)?.getEntity(env.world) }
            .filter { it.javaClass in HexTweaks.sacrificialEntityTypes && env.isEntityInRange(it) }
        val villagers = targets.filterIsInstance<Villager>().filterNot(HexAPI.instance()::isBrainswept)
        val points = villagers.sumOf { 1 shl (it.villagerData.level - 1) }
        val sprays = villagers
            .map { ParticleSpray.burst(it.position(), 1.0, 5) }
        val pos = BlockPos.containing(target)
        if (targetIota is Vec3Iota) env.assertPosInRangeForEditing(pos)
        val effect = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
                if (targetIota !is Vec3Iota || !env.canEditBlockAt(pos)) return
                val handlers = HexTweaks.massSacrificeHandlers.entries.filter { it.key <= points }.sortedByDescending { it.key }
                for ((_, handler) in handlers) {
                    if (!handler.call(targets, pos, points, env)) continue
                    targets.filterIsInstance<Mob>().filter {
                        it.isAlive && !it.type.builtInRegistryHolder().`is`(HexTags.Entities.NO_BRAINSWEEPING)
                            && !HexAPI.instance().isBrainswept(it)
                    }.forEach(HexAPI.instance()::brainsweep)
                    break
                }
            }
        }
        return SpellAction.Result(effect, MediaConstants.SHARD_UNIT * sprays.size, listOf(ParticleSpray.cloud(target, 2.0, 30)) + sprays)
    }
}
