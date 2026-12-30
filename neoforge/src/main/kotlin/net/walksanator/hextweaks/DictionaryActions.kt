package net.walksanator.hextweaks

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.OperationResult
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage
import at.petrak.hexcasting.api.casting.eval.vm.FrameForEach
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.DoubleIota
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.iota.NullIota
import at.petrak.hexcasting.api.casting.iota.PatternIota
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.mishaps.MishapBadOffhandItem
import at.petrak.hexcasting.api.casting.mishaps.MishapInvalidIota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughArgs
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import at.petrak.hexcasting.api.utils.TreeList
import at.petrak.hexcasting.common.items.storage.ItemSpellbook
import at.petrak.hexcasting.common.lib.hex.HexActions
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player

internal fun registerDictionaries() {
    fun register(name: String, angles: String, count: Int, run: (List<Iota>, CastingEnvironment) -> List<Iota>) {
        HexTweaks.register("dict/$name", angles, HexDir.NORTH_EAST, object : ConstMediaAction {
            override val argc = count
            override fun execute(args: List<Iota>, env: CastingEnvironment) = run(args, env)
        })
    }
    register("new", "qaqwaq", 0) { _, _ -> listOf(DictionaryIota()) }
    register("from", "qaqwaqeqdweeew", 2) { args, env ->
        val dict = DictionaryIota()
        val keys = args.getList(0, 2)
        val values = args.getList(1, 2)
        for ((key, value) in keys.zip(values)) {
            if (!DictionaryIota.allowed(key)) continue
            if (!DictionaryIota.allowed(value)) throw invalid(value, 0, "cannotbevalue")
            if (dict.entries.size >= DictionaryIota.MAX_ENTRIES)
                throw invalid(key, 1, "dictionary_full")
            trueName(key, value, env)?.let { throw it }
            dict.put(key, value)
        }
        listOf(dict)
    }
    register("break", "qaqwaqdwqqqwae", 1) { args, _ ->
        val entries = args[0].dictionary(0).entries
        listOf(ListIota(entries.map { it.key }), ListIota(entries.map { it.value }))
    }
    register("break/single", "qaqwaqdwqqqwq", 1) { args, _ ->
        val entry = args[0].dictionary(0).entries.firstOrNull()
        listOf(entry?.key ?: NullIota(), entry?.value ?: NullIota())
    }
    register("size", "qaqwaqeewaqaeaq", 1) { args, _ ->
        listOf(DoubleIota(args[0].dictionary(0).entries.size.toDouble()))
    }
    register("set", "qaqwaqdqedqde", 3) { args, env ->
        val dict = args[0].dictionary(2)
        val key = args[1]
        val value = args[2]
        if (dict.entries.size < DictionaryIota.MAX_ENTRIES && DictionaryIota.allowed(key) &&
            DictionaryIota.allowed(value) && trueName(key, value, env) == null) {
            dict.put(key, value)
        }
        listOf(dict)
    }
    register("get", "qaqwaqdadeeed", 2) { args, _ ->
        val dict = args[0].dictionary(1)
        val key = args[1].validKey()
        listOf(dict, dict.lookup(key))
    }
    register("remove", "qaqwaqeqdd", 2) { args, _ ->
        val dict = args[0].dictionary(1)
        dict.remove(args[1].validKey())
        listOf(dict)
    }
    HexTweaks.register("dict/thoths", "qaqwaqedadad", HexDir.NORTH_EAST, DictionaryThoth)
}

private fun Iota.dictionary(position: Int) = this as? DictionaryIota ?: throw invalid(this, position, "notadict")
private fun Iota.validKey() = apply { if (!DictionaryIota.allowed(this)) throw invalid(this, 0, "cannotbekey") }
private fun invalid(datum: Iota, position: Int, key: String) =
    MishapInvalidIota(datum, position, Component.translatable("hextweaks.mishap.$key"))

private fun trueName(key: Iota, value: Iota, env: CastingEnvironment) =
    MishapOthersName.getTrueNameMishapFromArgs(env.world, listOf(key, value), env.castingEntity as? Player)

private object DictionaryThoth : Action {
    override fun operate(env: CastingEnvironment, image: CastingImage, continuation: SpellContinuation): OperationResult {
        val stack = image.stack
        if (stack.size < 2) throw MishapNotEnoughArgs(2, stack.size)
        val args = stack.takeRight(2)
        val code = args.getList(0, 2)
        val dict = args[1].dictionary(0)
        val entries = TreeList.from<Iota>(dict.entries.map { DictionaryIota(listOf(it)) })
        val breakEntry = HexActions.REGISTRY.getValue(HexTweaks.actionKey("dict/break/single"))!!.prototype()
        val program = TreeList.empty<Iota>().appended(PatternIota(breakEntry)).appendedAll(code)
        val frame = FrameForEach(entries, program, TreeList.empty(), stack.dropRight(2), TreeList.empty())
        return OperationResult(image.copy(stack = TreeList.empty()), emptyList(), continuation.pushFrame(frame), HexEvalSounds.THOTH.get())
    }
}

internal class FlipPage(private val increase: Boolean) : ConstMediaAction {
    override val argc = 0
    override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
        val held = env.getHeldItemToOperateOn { stack ->
            val holder = HexAPI.instance().findIotaHolder(stack)
            holder?.readIota() != null || holder?.emptyIota() != null
        }
        if (held?.stack()?.item !is ItemSpellbook) throw MishapBadOffhandItem.of(held?.stack(), "hextweaks.spellbook")
        ItemSpellbook.rotatePageIdx(held.stack(), increase, env.world)
        return emptyList()
    }
}
