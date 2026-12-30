package net.walksanator.hextweaks

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.ChatFormatting
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.StreamCodec

internal class DictionaryIota(entries: List<Entry> = emptyList()) : Iota({ TYPE }) {
    data class Entry(val key: Iota, val value: Iota)

    internal val entries = entries.toMutableList()
    internal fun lookup(key: Iota) = entries.firstOrNull { Iota.tolerates(it.key, key) }?.value ?: NullIota()

    internal fun put(key: Iota, value: Iota) {
        val index = entries.indexOfLast { Iota.tolerates(it.key, key) }
        if (index == -1) entries.add(Entry(key, value))
        else entries[index] = entries[index].copy(value = value)
    }

    internal fun remove(key: Iota) {
        val index = entries.indexOfLast { Iota.tolerates(it.key, key) }
        if (index >= 0) entries.removeAt(index)
    }

    override fun isTruthy(env: CastingEnvironment?) = entries.isNotEmpty()
    override fun toleratesOther(that: Iota?) = that is DictionaryIota
    override fun hashCode() = DictionaryIota::class.java.hashCode()
    override fun size() = entries.size * 2
    override fun subIotas() = entries.flatMap { listOf(it.key, it.value) }
    override fun display(): Component {
        val text = Component.empty()
        entries.forEachIndexed { index, entry ->
            if (index != 0) text.append(", ")
            text.append(entry.key.display()).append(": ").append(entry.value.display())
        }
        return Component.translatable("hextweaks.iota.dictionary", text).withStyle(ChatFormatting.AQUA)
    }

    companion object {
        const val MAX_ENTRIES = 32

        fun allowed(datum: Iota) = datum !is DictionaryIota && datum !is ListIota

        private val entryCodec = RecordCodecBuilder.create<Entry> { instance ->
            instance.group(
                IotaType.TYPED_CODEC.fieldOf("key").forGetter(Entry::key),
                IotaType.TYPED_CODEC.fieldOf("value").forGetter(Entry::value)
            ).apply(instance, ::Entry)
        }
        private val codec = entryCodec.sizeLimitedListOf(MAX_ENTRIES).fieldOf("entries")
            .xmap(::DictionaryIota) { it.entries.toList() }
        private val stream = object : StreamCodec<RegistryFriendlyByteBuf, DictionaryIota> {
            override fun encode(buffer: RegistryFriendlyByteBuf, value: DictionaryIota) {
                buffer.writeVarInt(value.entries.size)
                for (entry in value.entries) {
                    IotaType.TYPED_STREAM_CODEC.encode(buffer, entry.key)
                    IotaType.TYPED_STREAM_CODEC.encode(buffer, entry.value)
                }
            }

            override fun decode(buffer: RegistryFriendlyByteBuf): DictionaryIota {
                val count = buffer.readVarInt()
                require(count in 0..MAX_ENTRIES) { "Invalid dictionary entry count: $count" }
                return DictionaryIota(List(count) {
                    Entry(IotaType.TYPED_STREAM_CODEC.decode(buffer), IotaType.TYPED_STREAM_CODEC.decode(buffer))
                })
            }
        }

        val TYPE = object : IotaType<DictionaryIota>() {
            override fun codec() = codec
            override fun streamCodec(): StreamCodec<RegistryFriendlyByteBuf, DictionaryIota> = stream
            override fun color() = 0x00ffaa
        }
    }
}
