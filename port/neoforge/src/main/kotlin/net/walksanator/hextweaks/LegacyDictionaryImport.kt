package net.walksanator.hextweaks

import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationNbt
import at.petrak.hexcasting.api.casting.iota.BooleanIota
import at.petrak.hexcasting.api.casting.iota.GarbageIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.Vec3Iota
import at.petrak.hexcasting.common.items.storage.ItemFocus
import at.petrak.hexcasting.common.lib.HexDataComponents
import at.petrak.hexcasting.common.lib.HexItems
import net.minecraft.commands.Commands
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.ByteTag
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.LongArrayTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.resources.RegistryOps
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.RegisterCommandsEvent

internal object LegacyDictionaryImport {
    private const val FOCUS_DATA = "data"
    private const val TYPE = "hexcasting:type"
    private const val DATA = "hexcasting:data"

    fun register(event: RegisterCommandsEvent) {
        event.dispatcher.register(Commands.literal("hextweaks").then(Commands.literal("import_dictionary")
            .executes { context ->
                val source = context.source
                val stack = source.playerOrException.mainHandItem
                val ops = RegistryOps.create(NbtOps.INSTANCE, source.level.registryAccess())
                val restored = try {
                    restore(stack, ops)
                } catch (_: IllegalArgumentException) {
                    false
                }
                if (restored) {
                    source.sendSuccess({ Component.translatable("commands.hextweaks.import_dictionary.done") }, false)
                    1
                } else {
                    source.sendFailure(Component.translatable("commands.hextweaks.import_dictionary.refused"))
                    0
                }
            }))
    }

    private fun restore(stack: ItemStack, ops: RegistryOps<Tag>): Boolean {
        if (!stack.`is`(HexItems.FOCUS.get()) || stack.has(HexDataComponents.IOTA_HOLDER_IOTA.get())) return false
        val old = stack.get(DataComponents.CUSTOM_DATA)?.copyTag() ?: return false
        val envelope = old.getCompound(FOCUS_DATA).orElse(null) ?: return false
        if (envelope.getStringOr(TYPE, "") != "hextweaks:dictionary") return false
        val data = requireNotNull(envelope.getCompound(DATA).orElse(null))
        val keys = requireNotNull(data.getList("k").orElse(null))
        val values = requireNotNull(data.getList("v").orElse(null))
        require(keys.size == values.size && keys.size <= DictionaryIota.MAX_ENTRIES)
        val entries = keys.indices.map { index ->
            DictionaryIota.Entry(read(keys[index], ops), read(values[index], ops))
        }

        stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), DictionaryIota(entries))
        old.remove(FOCUS_DATA)
        if (!stack.has(HexDataComponents.ITEM_VARIANT.get())) {
            old.getInt("variant").orElse(null)?.let { variant ->
                stack.set(HexDataComponents.ITEM_VARIANT.get(), (stack.item as ItemFocus).clampVariant(variant))
                old.remove("variant")
            }
        }
        old.getBoolean("sealed").orElse(null)?.let { sealed ->
            if (sealed) ItemFocus.seal(stack)
            old.remove("sealed")
        }
        if (old.isEmpty) stack.remove(DataComponents.CUSTOM_DATA)
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(old))
        return true
    }

    private fun read(raw: Tag, ops: RegistryOps<Tag>): Iota {
        require(raw is CompoundTag)
        val data = requireNotNull(raw.get(DATA))
        return when (val type = raw.getStringOr(TYPE, "")) {
            "hexcasting:pattern", "hexcasting:double" -> {
                val singleton = ListTag().apply { add(raw) }
                decode(LegacyContinuationNbt.iotas(singleton).first(), ops)
            }
            "hexcasting:boolean" -> BooleanIota(requireNotNull((data as? ByteTag)?.asBoolean()?.orElse(null)))
            "hexcasting:null" -> NullIota()
            "hexcasting:vec3" -> {
                val packed = (data as? LongArrayTag)?.asLongArray
                require(packed?.size == 3)
                val (x, y, z) = packed.map(Double::fromBits)
                require(x.isFinite() && y.isFinite() && z.isFinite())
                Vec3Iota(Vec3(x, y, z))
            }
            "moreiotas:string" -> {
                require(data is StringTag)
                decode(CompoundTag().apply { putString("type", type); put("value", data) }, ops)
            }
            else -> throw IllegalArgumentException("Unsupported original dictionary entry")
        }
    }

    private fun decode(raw: Tag, ops: RegistryOps<Tag>): Iota {
        val iota = requireNotNull(IotaType.TYPED_CODEC.parse(ops, raw).result().orElse(null))
        require(iota !is GarbageIota && DictionaryIota.allowed(iota))
        return iota
    }
}
