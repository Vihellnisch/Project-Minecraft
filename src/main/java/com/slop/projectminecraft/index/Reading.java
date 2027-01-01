package com.slop.projectminecraft.index;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** The world in the words {@link PrescriptGrammar} uses: what a creature, a thing or a block may be called, and how somebody stands. */
public final class Reading {
    private Reading() {}

    // ------------------------------------------------------------------ what things are

    /** {@code p}: whose pet it might be; {@code l}: whom it was that they met first, and greeted. */
    public static Set<String> kinds(Entity e, @Nullable Player p, @Nullable PrescriptTracker.Live l) {
        Set<String> k = new HashSet<>();
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        if (e.getType() == EntityType.GLOW_SQUID) k.add("squid");
        if (e.getType() == EntityType.CAVE_SPIDER) k.add("spider");
        if (e.getType() == EntityType.STRAY || e.getType() == EntityType.BOGGED) k.add("skeleton");
        if (e.getType() == EntityType.HUSK || e.getType() == EntityType.DROWNED || e.getType() == EntityType.ZOMBIE_VILLAGER) k.add("zombie");
        if (e.getType() == EntityType.MOOSHROOM) k.add("cow");
        k.add(id);
        if (e instanceof AbstractHorse) k.add("horse");
        if (e instanceof Boat) k.add("boat");
        if (e instanceof AbstractVillager) k.add("villager");
        if (e instanceof IronGolem) k.add("golem");
        if (e instanceof Enemy) k.add("monster");
        else if (e instanceof Animal || e instanceof WaterAnimal || e instanceof AmbientCreature) k.add("animal");
        if (person(e)) k.add("person");
        if (e instanceof Player) k.add("player");
        if (p != null && (e instanceof TamableAnimal t && t.isOwnedBy(p) || e instanceof AbstractHorse h && p.getUUID().equals(h.getOwnerUUID()))) k.add("pet");
        if (l != null) {
            if (e.getUUID().equals(l.first)) k.add("first");
            if (e.getUUID().equals(l.thing)) k.add("thing");
            if (e.getUUID().equals(l.greeted)) k.add("greeted");
            if (l.open != null && e instanceof Player && named(e, l.open.who)) k.add("friend");
        }
        return k;
    }

    static boolean named(@Nullable Entity e, String who) {
        return e instanceof Player p && !who.isEmpty() && p.getGameProfile().getName().equals(who);
    }

    /** Whoever a Prescript's about, if they're on the server. */
    @Nullable
    static ServerPlayer friend(ServerPlayer p, String who) {
        return who.isEmpty() ? null : p.server.getPlayerList().getPlayerByName(who);
    }

    /** How they stand to whoever it's about. */
    static void friend(ServerPlayer p, String who, Set<String> f) {
        ServerPlayer o = friend(p, who);
        if (o == null || o.level() != p.level() || !o.isAlive() || o.isSpectator()) return;
        double d = o.distanceTo(p);
        if (d <= 4.5) f.add("near:friend");
        if (d <= 24 && watched(p, p.getLookAngle()) == o) f.add("look:friend");
        if (d <= 32 && !p.hasLineOfSight(o)) f.add("hidden:friend");
        Vec3 to = p.position().subtract(o.position()).multiply(1, 0, 1);
        if (d <= 5.5 && to.lengthSqr() > 0.04 && to.normalize().dot(Vec3.directionFromRotation(0, o.getYHeadRot())) < -0.6) f.add("behind:friend");
    }

    static boolean person(Entity e) {
        return e instanceof AbstractVillager || e instanceof Player || e instanceof IndexMob || e instanceof com.slop.projectminecraft.pinky.JiaQiuScholar;
    }

    public static Set<String> kinds(ItemStack s) {
        Set<String> k = new HashSet<>();
        if (s.isEmpty()) return k;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        k.add(id);
        if (s.is(Tags.Items.FOODS_RAW_MEAT) || s.is(Items.BEEF) || s.is(Items.PORKCHOP) || s.is(Items.CHICKEN) || s.is(Items.MUTTON) || s.is(Items.RABBIT)) k.add("raw");
        if (s.is(Tags.Items.FOODS_COOKED_MEAT) || s.is(Items.COOKED_BEEF) || s.is(Items.COOKED_PORKCHOP) || s.is(Items.COOKED_CHICKEN) || s.is(Items.COOKED_MUTTON) || s.is(Items.COOKED_RABBIT))
            k.add("cooked");
        if (s.is(Items.ROTTEN_FLESH)) k.add("rotten");
        if (s.is(ItemTags.FISHES)) k.add("fish");
        if (s.is(Items.COOKIE) || s.is(Items.PUMPKIN_PIE) || s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES) || s.is(Items.HONEY_BOTTLE) || s.is(Items.MELON_SLICE)) k.add("sweet");
        if (s.is(Items.MILK_BUCKET)) k.add("milk");
        PotionContents pc = s.get(DataComponents.POTION_CONTENTS);
        if (s.is(Items.POTION) && pc != null && pc.is(Potions.WATER)) k.add("water");
        if (s.is(ItemTags.FLOWERS)) k.add("flower");
        if (s.is(ItemTags.DIRT)) k.add("dirt");
        if (s.is(Items.COBBLED_DEEPSLATE) || s.is(Items.MOSSY_COBBLESTONE)) k.add("cobblestone");
        if (s.is(Tags.Items.EGGS)) k.add("egg");
        if (s.is(Tags.Items.SEEDS)) k.add("seeds");
        if (s.is(ItemTags.SAPLINGS)) k.add("sapling");
        if (s.is(ItemTags.COALS)) k.add("coal");
        if (s.is(Items.SOUL_TORCH) || s.is(Items.REDSTONE_TORCH)) k.add("torch");
        if (id.contains("iron")) k.add("iron");
        if (id.contains("gold")) k.add("gold");
        if (s.isEnchanted()) k.add("enchanted");
        if (s.is(Items.CRAFTING_TABLE)) k.add("table");
        if (s.is(Items.TRAPPED_CHEST) || s.is(Items.BARREL)) k.add("chest");
        if (s.is(ItemTags.BOATS) || s.is(ItemTags.CHEST_BOATS)) k.add("boat");
        if (s.is(ItemTags.BEDS)) k.add("bed");
        if (s.is(ItemTags.SHOVELS)) k.add("shovel");
        if (s.is(Items.STONE)) k.add("smooth");
        return k;
    }

    /** {@code p} and {@code at}: whether it's part of their own house (null: just what it is). */
    public static Set<String> kinds(BlockState s, @Nullable ServerPlayer p, @Nullable BlockPos at) {
        Set<String> k = new HashSet<>();
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Tags.Blocks.STONES)) k.add("stone");
        if (s.is(BlockTags.DIRT)) k.add("dirt");
        if (s.is(BlockTags.LOGS)) k.add("log");
        if (s.is(BlockTags.LEAVES)) k.add("leaves");
        if (s.is(BlockTags.SAND)) k.add("sand");
        if (s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES)) k.add("glass");
        if (s.is(BlockTags.PLANKS)) k.add("planks");
        if (s.is(BlockTags.FLOWERS)) k.add("flower");
        String c = "_" + id + "_";
        if (c.contains("_red_") || s.is(Blocks.REDSTONE_BLOCK) || s.is(Blocks.POPPY) || s.is(Blocks.NETHER_WART_BLOCK)) k.add("red");
        if (c.contains("_white_") || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SNOW) || s.is(Blocks.QUARTZ_BLOCK) || s.is(Blocks.BONE_BLOCK)) k.add("white");
        if (c.contains("_black_") || s.is(Blocks.COAL_BLOCK) || s.is(Blocks.OBSIDIAN) || s.is(Blocks.BLACKSTONE)) k.add("black");
        if (c.contains("_yellow_") || s.is(Blocks.DANDELION) || s.is(Blocks.SUNFLOWER) || s.is(Blocks.GOLD_BLOCK) || s.is(Blocks.HAY_BLOCK)) k.add("yellow");
        if (s.is(BlockTags.DOORS)) k.add("door");
        if (s.getBlock() instanceof ChestBlock || s.getBlock() instanceof BarrelBlock || s.getBlock() instanceof EnderChestBlock) k.add("chest");
        if (s.is(Blocks.CRAFTING_TABLE)) k.add("table");
        if (s.getBlock() instanceof AbstractFurnaceBlock) k.add("furnace");
        if (s.getBlock() instanceof LeverBlock) k.add("lever");
        if (s.is(BlockTags.BUTTONS)) k.add("button");
        if (s.is(Blocks.BELL)) k.add("bell");
        if (s.is(BlockTags.FENCE_GATES)) k.add("gate");
        if (p == null || at == null) return k;
        BlockPos bed = bed(p);
        if (bed != null) {
            if (s.is(BlockTags.BEDS) && at.closerThan(bed, 2.5)) k.add("bed");
            if (at.closerThan(bed, 9) && at.getY() >= bed.getY() && s.isCollisionShapeFullBlock(p.level(), at) && !s.is(BlockTags.DIRT)) k.add("house");
        }
        return k;
    }

    /** Their bed, if it's in this world. */
    @Nullable
    static BlockPos bed(ServerPlayer p) {
        return p.getRespawnPosition() != null && p.getRespawnDimension() == p.level().dimension() ? p.getRespawnPosition() : null;
    }

    static boolean road(BlockState s) {
        return s.is(Blocks.DIRT_PATH) || s.is(Blocks.GRAVEL) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.STONE_BRICKS) || s.is(Blocks.MOSSY_STONE_BRICKS)
                || s.is(Blocks.CRACKED_STONE_BRICKS) || s.is(Blocks.BRICKS) || s.is(Blocks.SMOOTH_STONE) || s.is(Blocks.POLISHED_ANDESITE) || s.is(Blocks.POLISHED_DIORITE) || s.is(Blocks.POLISHED_GRANITE);
    }

    /** How dear a thing is (roughly): what "the most precious thing you carry" goes by. */
    static int worth(ItemStack s) {
        if (s.isEmpty()) return 0;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        int w = s.getRarity().ordinal() * 6 + (s.isDamageableItem() ? 3 : 0) + (id.contains("netherite") ? 16 : id.contains("diamond") || id.contains("emerald") ? 9 : id.contains("gold") ? 4 : id.contains("iron") ? 3 : 0);
        var en = s.getTagEnchantments();
        for (var h : en.keySet()) w += 2 + en.getLevel(h);
        return 1 + w;
    }

    // ------------------------------------------------------------------ how they stand

    /** Where they are and who's about: worked out twice a second. */
    static Set<String> place(ServerPlayer p) {
        Set<String> f = new HashSet<>();
        ServerLevel l = p.serverLevel();
        BlockPos feet = p.blockPosition();
        BlockState under = p.getBlockStateOn(), in = l.getBlockState(feet);
        if (p.onGround()) {
            if (under.is(Blocks.GRASS_BLOCK)) f.add("on:grass");
            if (under.is(BlockTags.SAND)) f.add("on:sand");
            if (road(under)) f.add("on:road");
            if (under.is(BlockTags.PLANKS) || under.is(BlockTags.WOODEN_SLABS) || under.is(BlockTags.WOODEN_STAIRS)) f.add("on:planks");
            if (kinds(under, null, null).contains("stone") || under.is(Blocks.COBBLESTONE)) f.add("on:stone");
        }
        BlockPos head = feet.above(p.isCrouching() ? 1 : 2);
        boolean sky = l.canSeeSky(BlockPos.containing(p.getEyePosition()));
        if (sky) f.add("sky");
        else for (int y = 0; y < 14; y++) {
            BlockState s = l.getBlockState(head.above(y));
            if (s.is(BlockTags.LEAVES)) {
                f.add("tree");
                break;
            }
            if (s.isAir() || s.getCollisionShape(l, head.above(y)).isEmpty()) continue;
            f.add("roof");
            break;
        }
        if (!sky && p.getY() < l.getSeaLevel() - 6 && l.getBrightness(net.minecraft.world.level.LightLayer.SKY, feet.above()) == 0) f.add("underground");
        if (l.dimensionType().hasSkyLight() && p.getBlockY() >= 100) f.add("high");
        boolean gap = false;
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST})
            gap |= solid(l, feet.relative(d)) && solid(l, feet.relative(d.getOpposite())) && solid(l, feet.relative(d).above()) && solid(l, feet.relative(d.getOpposite()).above())
                    && solid(l, feet.above(2)) && !solid(l, feet.relative(d.getClockWise())) && !solid(l, feet.relative(d.getCounterClockWise()));
        if (gap || in.is(BlockTags.DOORS)) f.add("doorway");
        for (BlockPos b : BlockPos.betweenClosed(feet.offset(-3, -1, -3), feet.offset(3, 2, 3))) {
            BlockState s = l.getBlockState(b);
            if (s.getBlock() instanceof BaseFireBlock || s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT) || s.getBlock() instanceof TorchBlock || s.is(Blocks.LAVA)
                    || s.getBlock() instanceof AbstractFurnaceBlock && s.getValue(AbstractFurnaceBlock.LIT)) {
                f.add("fire");
                break;
            }
        }
        BlockPos bed = bed(p);
        if (bed != null) f.add(bed.closerThan(feet, 16) ? "home" : bed.closerThan(feet, 200) ? "" : "away");
        if (l.isVillage(feet)) f.add("village");
        var biome = l.getBiome(feet);
        if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(BiomeTags.IS_JUNGLE)) f.add("forest");
        if (biome.is(BiomeTags.IS_RIVER)) f.add("river");
        long day = l.getDayTime() % 24000;
        if (day >= 22800 || day < 1500) f.add("dawn");
        if (day >= 5000 && day < 7000) f.add("noon");
        if (day >= 11500 && day < 13500) f.add("dusk");
        if (day >= 13000 && day < 23000) f.add("night");
        if (day >= 17000 && day < 19000) f.add("midnight");
        if (l.isRainingAt(BlockPos.containing(p.getEyePosition()))) f.add("rain");
        boolean alone = true;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), e -> e != p && e.isAlive())) {
            if (person(e) && !e.isSpectator()) alone = false;
            double d = e.distanceTo(p);
            if (d > 8) continue;
            Set<String> k = kinds(e, null, null);
            if (k.contains("animal") && e.hasLineOfSight(p)) f.add("watched");
            if (d <= 4.5) for (String n : List.of("animal", "monster", "villager")) if (k.contains(n)) f.add("near:" + n);
        }
        if (alone) f.add("alone");
        f.remove("");
        return f;
    }

    private static boolean solid(ServerLevel l, BlockPos b) {
        return l.getBlockState(b).isCollisionShapeFullBlock(l, b);
    }

    /** Everything about how they are this tick. {@code place}: {@link #place}; {@code wave}: they've just swung their arm. */
    static Set<String> facts(ServerPlayer p, Set<String> place, boolean wave, boolean still) {
        Set<String> f = new HashSet<>(place);
        float x = p.getXRot();
        if (x < -72) f.add("look:up");
        if (x > 72) f.add("look:down");
        if (x < -33 && x > -57) f.add("look:sky45");
        if (Math.abs(x) < 60) f.add("look:" + Direction.fromYRot(p.getYRot()).getName());
        if (wave) {
            f.add("waving");
            if (x < -72) f.add("waveup");
            if (x > 60) f.add("wavedown");
            if (x < -33 && x > -57) f.add("wave45");
        }
        if (p.isCrouching()) f.add("sneaking");
        if (p.isSprinting()) f.add("sprint");
        if (still) f.add("still");
        if (p.isInWater()) f.add("water");
        if (p.isInWaterRainOrBubble()) f.add("wet");
        if (p.getItemBySlot(EquipmentSlot.FEET).isEmpty()) f.add("barefoot");
        if (p.getFoodData().getFoodLevel() <= 12) f.add("hungry");
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty() || held.is(Index.SLIP.get())) f.add("empty");                    // (reading it isn't holding something)
        for (String k : kinds(held)) f.add("held:" + k);
        Vec3 look = p.getLookAngle();
        ServerLevel l = p.serverLevel();
        if (l.dimensionType().hasSkyLight() && place.contains("sky") && !l.isRaining()) {
            float a = l.getSunAngle(1);
            Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0);
            if (sun.y > -0.05 && look.dot(sun) > 0.97) f.add("look:sun");
            if (sun.y < 0.05 && look.dot(sun) < -0.97) f.add("look:moon");
        }
        LivingEntity at = watched(p, look);
        if (at != null) for (String k : kinds(at, null, null)) f.add("look:" + k);
        return f;
    }

    /** Whom they're looking at. */
    @Nullable
    static LivingEntity watched(ServerPlayer p, Vec3 look) {
        Vec3 eye = p.getEyePosition();
        LivingEntity best = null;
        double near = 24;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(look.scale(24)).inflate(1.5), e -> e != p && e.isAlive())) {
            double d = e.distanceTo(p);
            if (d < near && e.getBoundingBox().inflate(0.25).clip(eye, eye.add(look.scale(25))).isPresent() && p.hasLineOfSight(e)) {
                best = e;
                near = d;
            }
        }
        return best;
    }

    /** What the grammar has to work with for them. */
    static PrescriptGrammar.Ctx ctx(ServerPlayer p) {
        boolean pet = false;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48))) pet |= kinds(e, p, null).contains("pet");
        boolean gear = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            gear |= s.isEnchanted();
        }
        // (somebody who's about: not across the world, and not in a mode where nothing can be done to them)
        List<ServerPlayer> about = p.serverLevel().getPlayers(o -> o != p && o.isAlive() && o.gameMode.isSurvival() && o.distanceToSqr(p) < 400 * 400);
        ServerPlayer o = about.isEmpty() ? null : about.get(p.getRandom().nextInt(about.size()));
        boolean company = o != null && p.server.isPvpAllowed() && p.canHarmPlayer(o);
        return new PrescriptGrammar.Ctx(company, pet, bed(p) != null, gear, p.level().isRainingAt(p.blockPosition().above(2)), com.slop.projectminecraft.Config.PRESCRIPT_CRUELTY.get().ordinal(), o == null ? "" : o.getGameProfile().getName());
    }
}
