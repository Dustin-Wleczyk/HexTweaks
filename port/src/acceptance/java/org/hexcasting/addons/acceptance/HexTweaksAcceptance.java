package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.circles.CircleExecutionState;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder;
import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.common.lib.HexBlocks;
import net.walksanator.hextweaks.HexTweaks;
import io.yukkuric.hexop.personal_mana.PersonalManaHolder;
import com.klikli_dev.modonomicon.data.BookDataManager;
import com.mojang.serialization.Dynamic;
import at.petrak.hexcasting.api.casting.iota.EntityIota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.Vec3Iota;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.common.casting.PatternRegistryManifest;
import at.petrak.hexcasting.common.items.storage.ItemScroll;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.Vec3;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.UUID;

@Mod("hextweaks_acceptance")
public final class HexTweaksAcceptance {
    private static final Logger LOG = LoggerFactory.getLogger(HexTweaksAcceptance.class);
    private static final BlockPos STORAGE = new BlockPos(6, 82, 6);
    private static final long FUND = 200_000_000;
    private static final boolean MASS_MIND_FLAY = Boolean.getBoolean("hextweaks.mass_mindflay");
    private static final BlockPos TARGET = STORAGE.north(3);
    private static final BlockPos IMPETUS = TARGET.west(2);
    private ServerPlayer player;
    private CastingVM lastCast;

    public HexTweaksAcceptance() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            var level = event.getServer().overworld();
            level.setChunkForced(0, 0, true);
            level.getChunk(0, 0);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (event.getServer().getTickCount() != 25) return;
            try {
                run(event.getServer().overworld());
            } catch (Throwable failure) {
                LOG.error("HEXTWEAKS ACCEPTANCE FAIL", failure);
            } finally {
                event.getServer().halt(false);
            }
        });
    }

    private static void check(boolean success, String reason) {
        if (!success) throw new AssertionError(reason);
    }

    @SuppressWarnings("unchecked")
    private static ActionRegistryEntry action(ResourceKey<ActionRegistryEntry> key) {
        var registry = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        return registry.getValue(key);
    }

    private static ResourceKey<ActionRegistryEntry> key(String id) {
        return ResourceKey.create(HexRegistries.ACTION, Identifier.parse(id));
    }

    private boolean cast(HexPattern pattern, Iota... args) {
        var image = new CastingImage(TreeList.from(List.of(args)), 0, TreeList.empty(), false, false, 0, Map.of());
        lastCast = new CastingVM(image, new StaffCastEnv(player, InteractionHand.MAIN_HAND));
        return lastCast.queueExecuteAndWrapIota(new PatternIota(pattern), player.level()).getResolutionType().getSuccess();
    }

    private long media() {
        return HexAPI.instance().findMediaHolder(player.getInventory().getItem(10)).withdrawMedia(-1, true);
    }

    private void run(ServerLevel world) throws Exception {
        var dir = FMLPaths.GAMEDIR.get();
        boolean restoring = Files.exists(dir.resolve("captured.txt"));
        player = new ServerPlayer(world.getServer(), world, new GameProfile(new UUID(491, 918), "TweaksProbe"),
                ClientInformation.createDefault());
        player.connection = FakePlayerFactory.getMinecraft(world).connection;
        player.connection.markClientLoaded();
        player.setPos(5.5, 82, 6.5);
        world.addNewPlayer(player);
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), FUND, FUND));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
        var advancement = world.getServer().getAdvancements().get(Identifier.parse("hexcasting:enlightenment"));
        for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
        if (restoring) restore(world);
        else {
            capture(world);
            Files.writeString(dir.resolve("captured.txt"), "real grand scroll, normal ancient scroll, and native pattern signatures");
        }
        exerciseDictionary(world, restoring);
        if (MASS_MIND_FLAY) exerciseMassMindflay(world, restoring);
        if (Boolean.getBoolean("hextweaks.utility_guides")) verifyUtilityGuides(world, restoring);
        if (Boolean.getBoolean("hextweaks.nausea_guide")) verifyNausea(world, restoring);
        if (Boolean.getBoolean("hextweaks.grand_guides")) verifyGrandGuides(world);
        if (Boolean.getBoolean("hextweaks.legacy_dictionary")) verifyLegacyDictionary(world, restoring);
        if (Boolean.getBoolean("hextweaks.legacy_rerolls")) verifyLegacyRerolls(world, restoring);
        LOG.info(restoring ? "HEXTWEAKS RESTART PASS" : "HEXTWEAKS CAPTURE PASS");
        Files.writeString(dir.resolve("acceptance-result.txt"), "PASS " + Files.readString(dir.resolve("expected-token.txt")));
    }

    private static final String CRAFT = "hextweaks:craft/grandscroll";
    private static final String REROLL = "hextweaks:grand/reroll";
    private static final String MASS = "hextweaks:grand/massbrainsweep";

    private static ItemStack legacyScroll(ServerLevel world, String item, String spell, Tag count) {
        var tag = new CompoundTag();
        tag.putString("op_id", spell);
        tag.put("rerolls", count);
        tag.putString("legacy_fixture_note", "retained");
        var envelope = new CompoundTag();
        envelope.putString("id", item);
        envelope.putByte("Count", (byte) 1);
        envelope.put("tag", tag);
        var converted = DataFixers.getDataFixer().update(References.ITEM_STACK,
                new Dynamic<>(NbtOps.INSTANCE, envelope), 3120, SharedConstants.getCurrentVersion().dataVersion().version());
        return ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, world.registryAccess()), converted.getValue())
                .getOrThrow();
    }

    private void verifyLegacyRerolls(ServerLevel world, boolean restoring) {
        player.getInventory().setItem(10,
                ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), FUND, FUND));
        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        if (restoring) {
            var grand = drop(world, chest.getItem(4).copy(), STORAGE.east());
            var ancient = drop(world, chest.getItem(5).copy(), STORAGE.east(2));
            checkReroll(world, grand, 4, true);
            checkReroll(world, ancient, 3, false);
            check(grand.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getIntOr("rerolls", -1) == 3,
                    "the stale legacy count stays preserved while the native count wins on repeat");
            return;
        }
        var unknown = drop(world, legacyScroll(world, "hextweaks:crystallized_scroll", "missing:action",
                IntTag.valueOf(3)), STORAGE.east());
        var malformed = drop(world, legacyScroll(world, "hextweaks:crystallized_scroll", MASS,
                StringTag.valueOf("not an original int")), STORAGE.east(2));
        var reroll = action(key(REROLL)).prototype();
        long before = media();
        check(!cast(reroll, new EntityIota(unknown)) && !cast(reroll, new EntityIota(malformed))
                && media() == before && !unknown.getItem().has(HexTweaks.REROLLS.get())
                && !malformed.getItem().has(HexTweaks.REROLLS.get()),
                "unknown legacy actions and malformed legacy counts leave their original stacks untouched");

        var grand = drop(world, legacyScroll(world, "hextweaks:crystallized_scroll", MASS, IntTag.valueOf(3)),
                STORAGE.east());
        var ancient = drop(world, legacyScroll(world, "hexcasting:scroll_small", "hexcasting:brainsweep",
                IntTag.valueOf(2)), STORAGE.east(2));
        check(!grand.getItem().has(HexDataComponents.ACTION.get()) && !ancient.getItem().has(HexTweaks.REROLLS.get()),
                "Minecraft's real 1.19.2 item fix retains both historical fields as custom data");
        checkReroll(world, grand, 3, true);
        checkReroll(world, ancient, 2, false);
        check(grand.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getStringOr("legacy_fixture_note", "")
                .equals("retained"), "paying for a native reroll preserves unrelated legacy components");
        chest.setItem(4, grand.getItem().copy());
        chest.setItem(5, ancient.getItem().copy());
    }

    private void verifyUtilityGuides(ServerLevel world, boolean restoring) {
        var iteration = "hextweaks:itter";
        var entry = action(key(iteration));
        check(entry != null, "original Pebbles' Purification drawing is registered");
        var drawn = HexPattern.fromAngleString("wdwaw", HexDir.NORTH_EAST);
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), FUND, FUND));
        var before = media();
        check(cast(drawn, new DoubleIota(4.5)), "original pattern rounds to the nearest integer");
        var entries = ((ListIota) lastCast.getImage().getStack().get(0)).getList();
        check(entries.size() == 5 && entries.get(0).equals(new DoubleIota(0)) && entries.get(4).equals(new DoubleIota(4)),
                "original iteration produces zero through the rounded count less one");
        var prefix = new Vec3Iota(Vec3.ZERO);
        check(cast(drawn, prefix, new DoubleIota(2))
                && lastCast.getImage().getStack().get(0).equals(prefix)
                && lastCast.getImage().getStack().get(1) instanceof ListIota,
                "the northeast original Pebbles drawing leaves a lower stack value in place");
        var inequality = HexPattern.fromAngleString("wdwaw", HexDir.EAST);
        check(cast(inequality, new DoubleIota(0), new DoubleIota(1))
                && lastCast.getImage().getStack().get(0) instanceof at.petrak.hexcasting.api.casting.iota.BooleanIota equalTypes
                && !equalTypes.getBool(),
                "the east original base drawing still compares two numeric types");
        check(cast(drawn, new DoubleIota(0))
                && ((ListIota) lastCast.getImage().getStack().get(0)).getList().isEmpty(), "zero produces an empty list");
        check(!cast(drawn, new Vec3Iota(Vec3.ZERO)), "nonnumeric input causes a native mishap");
        check(!cast(drawn, new DoubleIota(-1)), "a negative count causes a native mishap");
        check(!cast(drawn, new DoubleIota(1022)), "an oversized list causes a native mishap");
        check(cast(drawn, new DoubleIota(Double.POSITIVE_INFINITY))
                && ((ListIota) lastCast.getImage().getStack().get(0)).getList().isEmpty(),
                "the base number iota normalizes infinity to zero");
        check(cast(drawn, new DoubleIota(1021)) && media() == before,
                "the largest writable list and all prior attempts cost zero media");
        var maximum = (ListIota) lastCast.getImage().getStack().get(0);
        check(maximum.getList().size() == 1021 && maximum.getList().get(1020).equals(new DoubleIota(1020)),
                "the maximum supported list reaches the original final numeric value");

        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        if (restoring) {
            var saved = HexAPI.instance().findIotaHolder(chest.getItem(9)).readIota();
            check(saved instanceof ListIota list && list.getList().size() == 1021
                    && list.getList().get(1020).equals(new DoubleIota(1020)), "the maximum list reopens from a native Focus");
        } else {
            var focus = new ItemStack(HexItems.FOCUS.get());
            check(HexAPI.instance().findIotaHolder(focus).writeIota(maximum, false), "native Focus accepts the maximum list");
            chest.setItem(9, focus);
        }

        var manager = BookDataManager.get();
        manager.tryBuildBooks(world);
        var book = manager.getBook(Identifier.parse("hexcasting:thehexbook"));
        var utility = book.getEntry(Identifier.parse("hexcasting:patterns/hextweaks_hextweaks_utility"));
        var dictionary = book.getEntry(Identifier.parse("hexcasting:patterns/hextweaks_hextweaks_dict"));
        check(!book.hasBuildFailed() && utility != null && utility.getPages().size() == 3
                && dictionary != null && dictionary.getPages().size() == 10, "both original guide entries load with all 13 pages");
        var utilityActions = List.of("page/right", "page/left", "itter");
        for (int page = 0; page < utilityActions.size(); page++) {
            var id = "hextweaks:" + utilityActions.get(page);
            check(utility.getPageNumberForId(id) == page && action(key(id)) != null, "utility anchor resolves " + id);
        }
        var dictionaryActions = List.of("new", "from", "break", "break/single", "size", "set", "get", "remove", "thoths");
        for (int page = 0; page < dictionaryActions.size(); page++) {
            var id = "hextweaks:dict/" + dictionaryActions.get(page);
            check(dictionary.getPageNumberForId(id) == page + 1 && action(key(id)) != null, "dictionary anchor resolves " + id);
        }
        LOG.info("HEXTWEAKS UTILITY {} PASS", restoring ? "RESTART" : "CAPTURE");
    }

    private void verifyNausea(ServerLevel world, boolean restoring) throws Exception {
        var id = "hextweaks:nausea";
        var action = action(key(id));
        check(action != null, "original Nadir of Nausea drawing is registered");
        var drawing = HexPattern.fromAngleString("weed", HexDir.EAST);
        var savedTarget = new UUID(12974, 19);
        if (restoring) {
            var saved = (Pig) world.getEntity(savedTarget);
            var effect = saved.getEffect(MobEffects.NAUSEA);
            check(effect != null && effect.getAmplifier() == 1 && effect.getDuration() > 0 && effect.getDuration() < 80,
                    "native player-independent target reopens with the original paid effect and remaining duration");
        }
        var target = EntityTypes.PIG.create(world, EntitySpawnReason.COMMAND);
        if (!restoring) target.setUUID(savedTarget);
        target.setPos(8.5, 86, 7.5);
        target.setNoGravity(true);
        target.setNoAi(true);
        check(world.addFreshEntity(target), "real living target is present");
        PersonalManaHolder.get(player).setMedia(0);
        var duration = new DoubleIota(4);
        var potency = new DoubleIota(2);
        var args = List.of(new EntityIota(target), duration, potency);
        var image = new CastingImage(TreeList.from(args), 0, TreeList.empty(), false, false, 0, Map.of());
        var env = new StaffCastEnv(player, InteractionHand.MAIN_HAND);
        var dust = MediaConstants.DUST_UNIT;
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 5 * dust + 23, 5 * dust + 23));
        action.action().operate(env, image, SpellContinuation.Done.INSTANCE);
        check(!target.hasEffect(MobEffects.NAUSEA) && media() == 5 * dust + 23, "spell preview leaves effect and fees untouched");
        check(!cast(drawing, new Vec3Iota(Vec3.ZERO), duration, potency)
                && !cast(drawing, new EntityIota(target), new DoubleIota(-1), potency)
                && !cast(drawing, new EntityIota(target), duration, new DoubleIota(128)),
                "invalid carrier, negative time and excessive potency refuse");
        check(!target.hasEffect(MobEffects.NAUSEA) && media() == 5 * dust + 23, "invalid casts leave effect and fees untouched");
        player.getInventory().setItem(10, ItemStack.EMPTY);
        check(!cast(drawing, new EntityIota(target), duration, potency) && !target.hasEffect(MobEffects.NAUSEA),
                "the registered drawing refuses a completely unfunded cast");
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 5 * dust + 23, 5 * dust + 23));
        check(cast(drawing, new EntityIota(target), duration, new DoubleIota(0.5))
                && target.getEffect(MobEffects.NAUSEA).getAmplifier() == 0 && media() == 5 * dust + 23 - dust / 4,
                "original fractional potency preserves its quadratic fee and uses the native amplifier floor");
        check(cast(drawing, new EntityIota(target), duration, potency) && media() == dust - dust / 4 + 23,
                "four seconds at potency two costs four dust");
        var effect = target.getEffect(MobEffects.NAUSEA);
        check(effect != null && effect.getDuration() == 80 && effect.getAmplifier() == 1, "paid native spell applies the requested effect");

        var manager = BookDataManager.get();
        manager.tryBuildBooks(world);
        var book = manager.getBook(Identifier.parse("hexcasting:thehexbook"));
        var page = book.getEntry(Identifier.parse("hexcasting:patterns/spells/hextweaks_nausea"));
        check(!book.hasBuildFailed() && page != null && page.getPages().size() == 1 && page.getPageNumberForId(id) == 0,
                "original localized Nadir of Nausea guide anchor resolves");
        LOG.info("HEXTWEAKS NAUSEA {} PASS", restoring ? "RESTART" : "CAPTURE");
    }

    private void verifyLegacyDictionary(ServerLevel world, boolean restoring) {
        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        var keyRows = oldRows(oldIota("hexcasting:double", DoubleTag.valueOf(8)),
                oldIota("moreiotas:string", StringTag.valueOf("archive")),
                oldIota("hexcasting:double", DoubleTag.valueOf(1)));
        var valueRows = oldRows(oldIota("hexcasting:double", DoubleTag.valueOf(81)),
                oldIota("hexcasting:double", DoubleTag.valueOf(42)),
                oldIota("hexcasting:null", new CompoundTag()));
        var usable = restoring ? chest.getItem(11) : oldDictionary(world, keyRows, valueRows);
        var unreadable = restoring ? chest.getItem(12) : oldDictionary(world, keyRows,
                oldRows(oldIota("hexcasting:double", DoubleTag.valueOf(81)),
                        oldIota("unavailable_mod:row", StringTag.valueOf("retain exact row")),
                        oldIota("hexcasting:null", new CompoundTag())));
        var untouched = unreadable.get(DataComponents.CUSTOM_DATA).copyTag();
        invokeLegacyDictionary(world, unreadable);
        check(unreadable.get(DataComponents.CUSTOM_DATA).copyTag().equals(untouched)
                && !unreadable.has(HexDataComponents.IOTA_HOLDER_IOTA.get()),
                "missing provider leaves the complete original dictionary intact");
        if (!restoring) {
            var mismatched = oldDictionary(world, keyRows, oldRows());
            var mismatchedData = mismatched.get(DataComponents.CUSTOM_DATA).copyTag();
            invokeLegacyDictionary(world, mismatched);
            check(mismatched.get(DataComponents.CUSTOM_DATA).copyTag().equals(mismatchedData)
                    && !mismatched.has(HexDataComponents.IOTA_HOLDER_IOTA.get()), "mismatched arrays do not truncate original keys");
            var nativeChoice = oldDictionary(world, keyRows, valueRows);
            var oldData = nativeChoice.get(DataComponents.CUSTOM_DATA).copyTag();
            nativeChoice.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), new DoubleIota(99));
            invokeLegacyDictionary(world, nativeChoice);
            check(nativeChoice.get(HexDataComponents.IOTA_HOLDER_IOTA.get()).equals(new DoubleIota(99))
                    && nativeChoice.get(DataComponents.CUSTOM_DATA).copyTag().equals(oldData), "existing native values win over historical rows");
        }
        var earlier = usable.copy();
        invokeLegacyDictionary(world, usable);
        check(usable.has(HexDataComponents.IOTA_HOLDER_IOTA.get())
                && usable.has(HexDataComponents.SEALED_IOTA_HOLDER.get())
                && usable.get(HexDataComponents.ITEM_VARIANT.get()) == 6
                && usable.getHoverName().getString().equals("Original Clerk")
                && usable.get(DataComponents.CUSTOM_DATA).copyTag().getStringOr("fixture_provenance", "").equals("keep")
                && !usable.get(DataComponents.CUSTOM_DATA).copyTag().contains("data"),
                "original Focus imports dictionary rows and preserves the name, seal, variant and custom data");
        if (restoring) check(ItemStack.matches(earlier, usable), "a repeated import leaves the saved native Focus exact");

        var saved = HexAPI.instance().findIotaHolder(usable).readIota();
        var stringTag = new CompoundTag();
        stringTag.putString("type", "moreiotas:string");
        stringTag.putString("value", "archive");
        var actionKey = IotaType.TYPED_CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, world.registryAccess()), stringTag).getOrThrow();
        number(dictionary("get", saved, actionKey).get(1), 42, "actual native lookup finds the old MoreIotas string key");
        number(dictionary("get", saved, new DoubleIota(8)).get(1), 81, "native lookup finds the original first row");
        var split = dictionary("break", saved);
        var ordered = ((ListIota) split.get(0)).getList();
        var values = ((ListIota) split.get(1)).getList();
        check(ordered.size() == 3 && ordered.get(0).equals(new DoubleIota(8))
                && ordered.get(1).equals(actionKey) && ordered.get(2).equals(new DoubleIota(1))
                && values.get(2) instanceof NullIota, "the original key/value sequence and explicit null remain exact");
        chest.setItem(11, usable);
        chest.setItem(12, unreadable);
        LOG.info("HEXTWEAKS LEGACY DICTIONARY {} PASS", restoring ? "RESTART" : "CAPTURE");
    }

    private void invokeLegacyDictionary(ServerLevel world, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        world.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "hextweaks import_dictionary");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
    }

    private static ItemStack oldDictionary(ServerLevel world, ListTag keys, ListTag values) {
        var rows = new CompoundTag();
        rows.put("k", keys);
        rows.put("v", values);
        var data = new CompoundTag();
        data.put("data", oldIota("hextweaks:dictionary", rows));
        data.putInt("variant", 6);
        data.putBoolean("sealed", true);
        data.putString("fixture_provenance", "keep");
        var display = new CompoundTag();
        display.putString("Name", "{\"text\":\"Original Clerk\"}");
        data.put("display", display);
        var original = new CompoundTag();
        original.putString("id", "hexcasting:focus");
        original.putByte("Count", (byte) 1);
        original.put("tag", data);
        var fixed = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, original), 3120,
                SharedConstants.getCurrentVersion().dataVersion().version());
        return ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, world.registryAccess()), fixed.getValue()).getOrThrow();
    }

    private static ListTag oldRows(CompoundTag... entries) {
        var list = new ListTag();
        for (var entry : entries) list.add(entry);
        return list;
    }

    private static CompoundTag oldIota(String type, Tag data) {
        var envelope = new CompoundTag();
        envelope.putString("hexcasting:type", type);
        envelope.put("hexcasting:data", data);
        return envelope;
    }

    private static void verifyGrandGuides(ServerLevel world) {
        var manager = BookDataManager.get();
        manager.tryBuildBooks(world);
        var book = manager.getBook(Identifier.parse("hexcasting:thehexbook"));
        var grand = "hexcasting:patterns/grand_spells/";
        var mass = book.getEntry(Identifier.parse(grand + "hextweaks_massmindflay"));
        var reroll = book.getEntry(Identifier.parse(grand + "hextweaks_reroll"));
        var craft = book.getEntry(Identifier.parse("hexcasting:patterns/great_spells/hextweaks_craftgrandscroll"));
        check(!book.hasBuildFailed() && mass != null && mass.getPageNumberForId(MASS) == 0
                && reroll != null && reroll.getPageNumberForId(REROLL) == 0
                && craft != null && craft.getPageNumberForId(CRAFT) == 0, "the original grand spell guide anchors load");
        boolean withHexal = ModList.get().isLoaded("hexal");
        for (String path : List.of("create_slipway", "destroy_slipway")) {
            var entry = book.getEntry(Identifier.parse(grand + "mass_mindflay/hextweaks_" + path));
            check(withHexal ? entry != null && entry.getPages().size() == 1 : entry == null,
                    "conditional " + path + " matches the real provider state");
        }
    }

    private static final class MassCircle extends CircleExecutionState {
        MassCircle(UUID owner) {
            super(IMPETUS, Direction.EAST, new HashSet<>(List.of(IMPETUS)), IMPETUS, Direction.EAST,
                    new CastingImage(TreeList.empty(), 0, TreeList.empty(), false, false, 0, Map.of()),
                    owner, null, 0L, IMPETUS.offset(-1, -1, -2), TARGET.offset(3, 2, 3));
        }
    }

    private void mass(ServerLevel world, BlockEntityAbstractImpetus impetus, List<Iota> entities,
                      Iota target, boolean success) {
        var image = new CastingImage(TreeList.from(List.of(new ListIota(entities), target)),
                0, TreeList.empty(), false, false, 0, Map.of());
        var vm = new CastingVM(image, new CircleCastEnv(world, new MassCircle(player.getUUID())));
        var result = vm.queueExecuteAndWrapIota(new PatternIota(action(key(MASS)).prototype()), world);
        check(result.getResolutionType().getSuccess() == success, "original grand drawing through the native circle VM");
    }

    private void exerciseMassMindflay(ServerLevel world, boolean restoring) throws Exception {
        boolean withHexal = ModList.get().isLoaded("hexal");
        var slipway = BuiltInRegistries.BLOCK.getValue(Identifier.parse("hexal:slipway"));
        var profile = FMLPaths.GAMEDIR.get();
        var api = HexAPI.instance();
        if (withHexal && restoring) {
            var first = (Villager) world.getEntity(UUID.fromString(Files.readString(profile.resolve("mass-subject.txt"))));
            check(world.getBlockState(TARGET).is(slipway) && first != null && api.isBrainswept(first),
                    "the real slipway and actual brainswept villager reopened in a second JVM");
        }
        world.setBlockAndUpdate(IMPETUS, HexBlocks.IMPETUS_RIGHTCLICK.get().defaultBlockState());
        var impetus = (BlockEntityAbstractImpetus) world.getBlockEntity(IMPETUS);
        var villagers = new ArrayList<Villager>();
        var args = new ArrayList<Iota>();
        for (int i = 0; i < 5; i++) {
            @SuppressWarnings("unchecked")
            var type = (EntityType<Villager>) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:villager"));
            var villager = new Villager(type, world);
            villager.setVillagerData(villager.getVillagerData().withLevel(5));
            villager.setNoAi(true);
            villager.setNoGravity(true);
            villager.setPos(Vec3.atCenterOf(TARGET.east(1 + i % 2).south(i / 2)));
            check(world.addFreshEntity(villager), "real villager subject entered the circle");
            villagers.add(villager);
            args.add(new EntityIota(villager));
        }
        args.add(new NullIota());
        args.add(new EntityIota(drop(world, new ItemStack(Items.STICK), TARGET.east())));
        var target = new Vec3Iota(Vec3.atCenterOf(TARGET));
        long cost = 5 * MediaConstants.SHARD_UNIT;
        impetus.setMedia(0);
        mass(world, impetus, args, target, false);
        check(villagers.stream().noneMatch(api::isBrainswept), "unfunded circle preserves every subject");
        if (!restoring) {
            impetus.setMedia(FUND);
            mass(world, impetus, args.subList(0, 4), target, true);
            check(world.getBlockState(TARGET).isAir() && villagers.stream().noneMatch(api::isBrainswept)
                    && impetus.getMedia() == FUND - 4 * MediaConstants.SHARD_UNIT,
                    "four masters fall below the creation threshold and an unsuccessful handler spares the subjects");
        }
        impetus.setMedia(FUND);
        mass(world, impetus, args, new EntityIota(villagers.getFirst()), true);
        check(villagers.stream().noneMatch(api::isBrainswept) && impetus.getMedia() == FUND - cost,
                "original entity-target cast charges only villagers and has no sacrifice effect");
        impetus.setMedia(FUND);
        mass(world, impetus, args, target, true);
        check(impetus.getMedia() == FUND - cost, "exact original per-villager debit");
        if (!withHexal) {
            check(world.getBlockState(TARGET).isAir() && villagers.stream().noneMatch(api::isBrainswept),
                    "standalone HexTweaks has no default handlers and leaves the subjects alone");
        } else if (!restoring) {
            check(world.getBlockState(TARGET).is(slipway) && villagers.stream().allMatch(api::isBrainswept),
                    "the highest eligible handler creates one actual slipway at eighty points");
            Files.writeString(profile.resolve("mass-subject.txt"), villagers.getFirst().getUUID().toString());
        } else {
            check(world.getBlockState(TARGET).isAir() && villagers.stream().allMatch(api::isBrainswept),
                    "creation refuses an existing slipway, then the lower handler destroys it and ends dispatch");
        }
    }

    private ItemEntity drop(ServerLevel world, ItemStack stack, BlockPos pos) {
        var entity = new ItemEntity(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        check(world.addFreshEntity(entity), "actual dropped scroll entered the world");
        return entity;
    }

    private static void checkPattern(ServerLevel world, ItemStack stack, boolean grand) {
        var selected = stack.get(HexDataComponents.ACTION.get());
        var pattern = stack.get(HexDataComponents.PATTERN.get());
        var expected = grand ? action(selected).prototype()
                : PatternRegistryManifest.getCanonicalStrokesPerWorld(selected, world);
        check(expected != null && pattern != null && pattern.getSignature().equals(expected.getSignature())
                && pattern.getOrientation() == expected.getOrientation(), "exact current scroll signature and direction");
        if (grand) {
            check(selected.equals(key(REROLL)) || selected.equals(key(MASS)), "original two-spell grand roll pool");
            check(pattern.getSignature().toAnglesString().contains("s"), "original overlapping grand strokes survive");
            check(!HexAPI.instance().findIotaHolder(stack).writeIota(new PatternIota(pattern), true),
                    "original crystallized scroll rejects a write");
        }
    }

    private void capture(ServerLevel world) {
        var craft = PatternRegistryManifest.getCanonicalStrokesPerWorld(key(CRAFT), world);
        var reroll = action(key(REROLL)).prototype();
        check(craft != null && !craft.getSignature().equals(action(key(CRAFT)).prototype().getSignature())
                && reroll.getSignature().toAnglesString().equals("qaqqqqwwawwqqeaddwwddas"),
                "real per-world craft lookup differs from prototype while grand registration keeps original overlaps");

        var candidate = ItemScroll.withPerWorldPattern(new ItemStack(HexItems.SCROLL_SMOL.get()), key("hexcasting:brainsweep"));
        candidate.getItem().inventoryTick(candidate, world, player, null);
        checkPattern(world, candidate, false);
        var ancient = drop(world, candidate, STORAGE.west());
        var source = drop(world, candidate.copy(), STORAGE.south());
        var crystal = STORAGE.north(2);
        world.setBlockAndUpdate(crystal, Blocks.STONE.defaultBlockState());
        check(!cast(craft, new EntityIota(source), new Vec3Iota(Vec3.atCenterOf(crystal))) && !source.isRemoved()
                && world.getBlockState(crystal).is(Blocks.STONE), "incorrect crafting block preserves source and target");
        world.setBlockAndUpdate(crystal, Blocks.BUDDING_AMETHYST.defaultBlockState());
        long before = media();
        check(cast(craft, new EntityIota(source), new Vec3Iota(Vec3.atCenterOf(crystal)))
                && source.isRemoved() && world.getBlockState(crystal).isAir()
                && before - media() == 10 * MediaConstants.CRYSTAL_UNIT, "original paid per-world craft consumes source and budding amethyst");
        var spawned = world.getEntitiesOfClass(ItemEntity.class, new AABB(crystal).inflate(3),
                entity -> entity.getItem().is(HexTweaks.SCROLL.get()));
        check(spawned.size() == 1, "craft yields exactly one genuine crystallized scroll");
        var grand = spawned.getFirst();
        checkPattern(world, grand.getItem(), true);
        checkReroll(world, grand, 0, true);
        checkReroll(world, ancient, 0, false);

        var mass = action(key(MASS)).prototype();
        check(!cast(mass, new ListIota(List.of()), new Vec3Iota(Vec3.atCenterOf(crystal))),
                "actual overlapping Mass Mindflay signature dispatches and denies staff casting without a circle");
        world.setBlockAndUpdate(STORAGE, Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        chest.setItem(0, grand.getItem().copy());
        chest.setItem(1, ancient.getItem().copy());
    }

    private void checkReroll(ServerLevel world, ItemEntity item, int uses, boolean grand) {
        long before = media();
        check(cast(action(key(REROLL)).prototype(), new EntityIota(item)), "actual overlapping reroll pattern casts");
        check(item.getItem().getOrDefault(HexTweaks.REROLLS.get(), 0) == uses + 1
                && before - media() == (long) (100 * MediaConstants.DUST_UNIT * Math.pow(1.25, uses)),
                "reroll increments the native counter and matches the original price curve");
        checkPattern(world, item.getItem(), grand);
    }

    private void restore(ServerLevel world) {
        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        var grand = chest.getItem(0).copy();
        var ancient = chest.getItem(1).copy();
        check(grand.is(HexTweaks.SCROLL.get()) && ancient.is(HexItems.SCROLL_SMOL.get())
                && grand.getOrDefault(HexTweaks.REROLLS.get(), 0) == 1
                && ancient.getOrDefault(HexTweaks.REROLLS.get(), 0) == 1, "both exact scroll counters survive disk reload");
        checkPattern(world, grand, true);
        checkPattern(world, ancient, false);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
        try {
            ItemStack.STREAM_CODEC.encode(buffer, grand);
            checkPattern(world, ItemStack.STREAM_CODEC.decode(buffer), true);
        } finally {
            buffer.release();
        }
        checkReroll(world, drop(world, grand, STORAGE.north(2)), 1, true);
        checkReroll(world, drop(world, ancient, STORAGE.south(2)), 1, false);
    }

    private TreeList<Iota> dictionary(String action, Iota... args) {
        check(cast(action(key("hextweaks:dict/" + action)).prototype(), args), "registered dictionary action " + action);
        return lastCast.getImage().getStack();
    }

    private static void number(Iota value, double expected, String description) {
        check(value instanceof DoubleIota number && number.getDouble() == expected, description);
    }

    private void exerciseDictionary(ServerLevel world, boolean restoring) {
        var chest = (ChestBlockEntity) world.getBlockEntity(STORAGE);
        var dictItem = restoring ? chest.getItem(2).copy() : new ItemStack(HexItems.FOCUS.get());
        var book = restoring ? chest.getItem(3).copy() : new ItemStack(HexItems.SPELLBOOK.get());
        var holder = HexAPI.instance().findIotaHolder(dictItem);
        Iota dict;
        if (restoring) {
            dict = holder.readIota();
            check(dict != null, "native dictionary survives world load through registered focus component");
        } else {
            dict = dictionary("new").get(0);
            dictionary("set", dict, new DoubleIota(1), new DoubleIota(11));
            dictionary("set", dict, new DoubleIota(2), new DoubleIota(22));
            dictionary("set", dict, new DoubleIota(1), new ListIota(List.of()));
            number(dictionary("size", dict).get(0), 2, "dictionary keeps exact original size");
            check(holder.writeIota(dict, false), "native focus accepts the original dictionary iota");
            chest.setItem(2, dictItem.copy());
        }
        number(dictionary("get", dict, new DoubleIota(1)).get(1), 11, "nested values are denied and original key remains");
        number(dictionary("get", dict, new DoubleIota(2)).get(1), 22, "lookup yields paired value, not key");
        check(dictionary("get", dict, new DoubleIota(3)).get(1) instanceof NullIota, "missing key yields Null while retaining dictionary");
        var thoth = dictionary("thoths", new ListIota(List.of()), dict);
        check(thoth.size() == 1 && thoth.get(0) instanceof ListIota result
                && result.getList().sameElements(TreeList.from(List.of(
                    new DoubleIota(1), new DoubleIota(11), new DoubleIota(2), new DoubleIota(22)))), "native Thoth frame emits original ordered key/value pairs");
        var lists = dictionary("break", dict);
        check(lists.get(0) instanceof ListIota keys && keys.getList().sameElements(TreeList.from(List.of(new DoubleIota(1),new DoubleIota(2))))
                && lists.get(1) instanceof ListIota values && values.getList().sameElements(TreeList.from(List.of(new DoubleIota(11),new DoubleIota(22)))),
                "original dictionary decomposition separates ordered keys and values");
        var newDict = dictionary("from", new ListIota(List.of(new DoubleIota(3), new DoubleIota(4))),
                new ListIota(List.of(new DoubleIota(33)))).get(0);
        number(dictionary("get", newDict, new DoubleIota(3)).get(1), 33, "two-list construction reads values from the second list");
        dictionary("remove", newDict, new DoubleIota(3));
        number(dictionary("size", newDict).get(0), 0, "remove deletes only the requested key");

        if (restoring) {
            check(book.is(HexItems.SPELLBOOK.get()) && ItemSpellbook.getPage(book, 0) == 2,
                    "native selected spellbook page survives restart");
        } else {
            book.set(HexDataComponents.SELECTED_SPELLBOOK_PAGE.get(), 1);
            HexAPI.instance().findIotaHolder(book).writeIota(new DoubleIota(10), false);
        }
        player.setItemInHand(InteractionHand.OFF_HAND, book);
        if (!restoring) {
            check(cast(action(key("hextweaks:page/right")).prototype()) && ItemSpellbook.getPage(book, 0) == 2,
                    "native right page spell advances the selected page");
            HexAPI.instance().findIotaHolder(book).writeIota(new DoubleIota(20), false);
            chest.setItem(3, book.copy());
        }
        number(HexAPI.instance().findIotaHolder(book).readIota(), 20, "selected book page reads correct native datum");
        check(cast(action(key("hextweaks:page/left")).prototype()) && ItemSpellbook.getPage(book, 0) == 1,
                "native left page spell moves to the previous page");
        number(HexAPI.instance().findIotaHolder(book).readIota(), 10, "previous page reads its distinct native datum");
    }

}
