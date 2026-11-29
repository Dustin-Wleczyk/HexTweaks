package net.walksanator.hextweaks

import at.petrak.hexcasting.api.HexRegistries
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import com.mojang.serialization.Codec
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.npc.villager.Villager
import net.minecraft.world.item.Rarity
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockBehaviour
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.fml.ModList
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.registries.DeferredRegister
import net.walksanator.hextweaks.mass_findflay.MassSacrificeHandler
import net.walksanator.hextweaks.mass_findflay.registerSlipwayHandlers
import java.util.function.Supplier

@Mod(HexTweaks.MOD_ID)
class HexTweaks(bus: IEventBus) {
    init {
        items.register(bus)
        blocks.register(bus)
        components.register(bus)
        actions.register(bus)
        iotas.register(bus)
        NeoForge.EVENT_BUS.addListener(LegacyDictionaryImport::register)
        if (ModList.get().isLoaded("hexal")) registerSlipwayHandlers(massSacrificeHandlers)
    }

    companion object {
        const val MOD_ID = "hextweaks"
        @JvmField val massSacrificeHandlers = mutableMapOf<Int, MassSacrificeHandler>()
        @JvmField val sacrificialEntityTypes = mutableListOf<Class<out Entity>>(Villager::class.java)
        internal fun id(path: String) = Identifier.fromNamespaceAndPath(MOD_ID, path)
        internal fun actionKey(path: String) = ResourceKey.create(HexRegistries.ACTION, id(path))

        private val items = DeferredRegister.createItems(MOD_ID)
        private val blocks = DeferredRegister.createBlocks(MOD_ID)
        private val components = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MOD_ID)
        private val iotas = DeferredRegister.create(HexRegistries.IOTA_TYPE, MOD_ID)
        internal val actions = DeferredRegister.create(HexRegistries.ACTION, MOD_ID)

        internal val dictionary = iotas.register("dictionary") { -> DictionaryIota.TYPE }
        @JvmField val SCROLL = items.registerItem("crystallized_scroll") { CrystallizedScroll(it.rarity(Rarity.EPIC)) }
        @JvmField val REROLLS = components.register("rerolls") { ->
            DataComponentType.builder<Int>().persistent(Codec.intRange(0, Int.MAX_VALUE))
                .networkSynchronized(ByteBufCodecs.VAR_INT).build()
        }
        internal val crystalBlock = blocks.registerBlock("crystallizedbookblock", ::CrystallizingBlock,
            Supplier { BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK) })

        init {
            items.registerSimpleBlockItem(crystalBlock)
            register("craft/grandscroll", "wqqewawqwqedawdweewaeqwawdaqwdewawdadwawqwawdadwaw", HexDir.WEST, CraftGrandScroll)
            register("grand/reroll", "qaqqqqwwawwqqeaddwwddas", HexDir.NORTH_EAST, RerollScroll, true)
            register("grand/massbrainsweep", "qeqwqwqwqwqeqaeqeaqeqaeqaqdededwaqdedsde", HexDir.NORTH_EAST, MassMindflay, true)
            register("page/right", "qqaw", HexDir.SOUTH_WEST, FlipPage(true))
            register("page/left", "eedw", HexDir.SOUTH_EAST, FlipPage(false))
            register("suicide", "dewdeqwwedaqedwadweqewwd", HexDir.WEST, SuspiciousGlyph)
            register("nausea", "weed", HexDir.EAST, NadirOfNausea)
            register("itter", "wdwaww", HexDir.NORTH_EAST, PebblesPurification)
            registerDictionaries()
        }

        internal fun register(path: String, signature: String, dir: HexDir, action: Action, overlaps: Boolean = false) {
            actions.register(path) { -> ActionRegistryEntry(HexPattern.fromAngleString(signature, dir, !overlaps), action) }
        }
    }
}
