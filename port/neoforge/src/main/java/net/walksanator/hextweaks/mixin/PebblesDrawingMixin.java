package net.walksanator.hextweaks.mixin;

import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.PatternShapeMatch;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.common.lib.hex.HexActions;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PatternIota.class)
abstract class PebblesDrawingMixin {
    private static final ResourceKey<ActionRegistryEntry> PEBBLES =
            ResourceKey.create(HexRegistries.ACTION, Identifier.parse("hextweaks:itter"));

    @ModifyVariable(method = "lookupAndOperate", at = @At("STORE"), ordinal = 0)
    private PatternShapeMatch hextweaks$resolvePebbles(PatternShapeMatch lookup, CastingVM vm) {
        if (!(lookup instanceof PatternShapeMatch.Normal match)) return lookup;
        var inequality = HexActions.TYPE_NOT_EQUALS.unwrapKey().orElseThrow();
        if (!match.key.equals(PEBBLES) && !match.key.equals(inequality)) return lookup;

        var stack = vm.getImage().getStack();
        var pattern = ((PatternIota) (Object) this).getPattern();
        // The two original drawings start northeast and east. With one number, only Pebbles can run.
        boolean pebbles = pattern.getOrientation() == HexDir.NORTH_EAST
                ? stack.size() < 2 || stack.getLast() instanceof DoubleIota
                : stack.size() == 1 && stack.getLast() instanceof DoubleIota;
        return new PatternShapeMatch.Normal(pebbles ? PEBBLES : inequality);
    }
}
