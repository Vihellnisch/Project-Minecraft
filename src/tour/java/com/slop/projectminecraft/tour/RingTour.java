package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.ring.RingRenderers;
import com.slop.projectminecraft.ring.CorridorDoor;
import com.slop.projectminecraft.ring.FauvistStudent;
import com.slop.projectminecraft.ring.Ring;
import com.slop.projectminecraft.ring.Rufo;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * ./gradlew runTourClient -DtourRing=true [-DtourOnly=ring_looks]: the Ring update.
 * ring_looks: Rufo on a sheet (her face close, walking, then in the wolf mask), the four Fauvist Students (the bear and the bird
 * walking too); the player in the Ring Suit with the Blood Brush and a three-coil Ring (the hand close); then the gallery set up in
 * the world: the four paintings and a canvas on a wall, the easel, a plinth, the two sculptures, the Corridor door shut and open,
 * Rufo and two Students among it; the hotbar of icons.
 * Screenshots tour_ring_*. Logs "TOUR ring ...". Delete run-tour/saves/ring_test first.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class RingTour {
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && Boolean.getBoolean("projectminecraft.tour.ring");
    private static final String WORLD = "ring_test";

    private record Stop(String name, int length) {}

    private static final List<Stop> STOPS = new ArrayList<>();

    static {
        STOPS.add(new Stop("ring_looks", 470));
        STOPS.add(new Stop("paint", 300));
        STOPS.add(new Stop("critique", 1000));
        STOPS.add(new Stop("student_moves", 400));
        STOPS.add(new Stop("corridor", 600));
        STOPS.add(new Stop("vandal", 480));
        STOPS.add(new Stop("rufo_moves", 880));
        STOPS.add(new Stop("rufo_fight", 760));
        STOPS.add(new Stop("ring_id", 980));
        STOPS.add(new Stop("hunt", 700));
        STOPS.add(new Stop("ring_fp", 170));
        String only = System.getProperty("projectminecraft.tour.only", "");
        if (!only.isEmpty()) STOPS.removeIf(st -> Arrays.stream(only.split(",")).noneMatch(st.name::equals));
    }

    private static boolean opened;
    private static int ticks = -1, quitting = -1;

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR ring " + s);
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED) return;
        if (event.getScreen() instanceof DeathScreen) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) mc.player.respawn();
            mc.setScreen(null);
            return;
        }
        if (opened || !(event.getScreen() instanceof TitleScreen)) return;
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0D);
        mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        Config.IMPACT_FRAMES.set(false);
        mc.options.pauseOnLostFocus = false;
        if (!mc.getWindow().isFullscreen()) mc.getWindow().toggleFullScreen();
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261217L, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), event.getScreen());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (ENABLED && quitting >= 0) {
            finish(mc);
            return;
        }
        if (!ENABLED || mc.player == null || mc.level == null || server == null) return;
        ticks++;
        if (ticks == 1) onServer(server, p -> {
            var level = p.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.setDayTime(6000);
        });
        int since = ticks - 40;
        if (since < 0) return;
        int at = 0;
        for (Stop s : STOPS) {
            if (since < at + s.length) {
                run(mc, server, s, since - at, STOPS.indexOf(s));
                return;
            }
            at += s.length;
        }
        log("done");
        finish(mc);
    }

    private static void run(Minecraft mc, MinecraftServer server, Stop s, int w, int index) {
        String shot = "tour_ring_" + String.format("%02d", index) + "_" + s.name;
        if (s.name.equals("ring_looks")) looks(mc, server, w, shot);
        if (s.name.equals("paint")) paint(mc, server, w, shot);
        if (s.name.equals("critique")) critique(mc, server, w, shot);
        if (s.name.equals("student_moves")) moves(mc, server, w, shot);
        if (s.name.equals("corridor")) corridor(mc, server, w, shot);
        if (s.name.equals("vandal")) vandal(mc, server, w, shot);
        if (s.name.equals("rufo_moves")) rufoMoves(mc, server, w, shot);
        if (s.name.equals("rufo_fight")) rufoFight(mc, server, w, shot);
        if (s.name.equals("ring_id")) ringId(mc, server, w, shot);
        if (s.name.equals("hunt")) hunt(mc, server, w, shot);
        // (just ring_id's set-up and its first-person part)
        if (s.name.equals("ring_fp")) ringId(mc, server, w <= 10 ? w : w + 689, shot);
    }

    private static Vec3 origin = Vec3.ZERO;

    private static void sheet(Minecraft mc, int w, int at, String shot, MobSheet sheet) {
        if (w == at) mc.setScreen(sheet);
        if (w == at + 20) grab(mc, shot);
    }

    private static void looks(Minecraft mc, MinecraftServer server, int w, String shot) {
        // Rufo
        sheet(mc, w, 2, shot + "_rufo", new MobSheet(l -> Ring.RUFO.get().create(l)));
        sheet(mc, w, 24, shot + "_rufo_face", new MobSheet(l -> Ring.RUFO.get().create(l)).zoom(2.6f).focus(2.1f));
        sheet(mc, w, 46, shot + "_rufo_walk", new MobSheet(l -> Ring.RUFO.get().create(l), true));
        if (w == 67) RingRenderers.tourMask = true;
        sheet(mc, w, 68, shot + "_rufo_mask", new MobSheet(l -> Ring.RUFO.get().create(l)));
        sheet(mc, w, 90, shot + "_rufo_mask_face", new MobSheet(l -> Ring.RUFO.get().create(l)).zoom(2.4f).focus(2.1f));
        if (w == 111) RingRenderers.tourMask = false;
        // the four Students, the bear and the bird walking
        for (int v = 0; v < FauvistStudent.VARIANTS; v++) {
            int kv = v;
            sheet(mc, w, 112 + v * 22, shot + "_student_" + v, new MobSheet(l -> {
                FauvistStudent st = Ring.STUDENT.get().create(l);
                st.setVariant(kv);
                return st;
            }));
        }
        for (int i = 0; i < 2; i++) {
            int kv = i * 2;
            sheet(mc, w, 200 + i * 22, shot + "_student_" + kv + "_walk", new MobSheet(l -> {
                FauvistStudent st = Ring.STUDENT.get().create(l);
                st.setVariant(kv);
                return st;
            }, true));
        }
        // the player: the Ring Suit, the brush, a three-coil Ring
        if (w == 243) onServer(server, p -> {
            p.getInventory().clearContent();
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Ring.JACKET.get()));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Ring.TROUSERS.get()));
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Ring.SHOES.get()));
            p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Ring.BLOOD_BRUSH.get()));
            p.getInventory().add(Ring.ring(3));
            log("looks: player in the suit, coils " + Ring.coils(Ring.ring(3)));
        });
        sheet(mc, w, 246, shot + "_player", new MobSheet(l -> mc.player));
        sheet(mc, w, 268, shot + "_player_hand", new MobSheet(l -> mc.player).zoom(2.6f).focus(0.85f));
        sheet(mc, w, 290, shot + "_player_walk", new MobSheet(l -> mc.player, true));
        // the gallery, in the world
        if (w == 312) {
            mc.setScreen(null);
            onServer(server, p -> {
                origin = p.position();
                var level = p.serverLevel();
                BlockPos o = BlockPos.containing(origin);
                for (int x = -8; x <= 7; x++)
                    for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(o.offset(x, y, 7), Blocks.WHITE_CONCRETE.defaultBlockState());
                for (int x = -8; x <= 7; x++)
                    for (int z = -2; z <= 7; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                int[] xs = {5, 2, -1, -4};
                for (int n = 0; n < 4; n++)
                    level.setBlockAndUpdate(o.offset(xs[n], 1, 6), Ring.ART.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(Ring.Art.ART, n));
                level.setBlockAndUpdate(o.offset(-7, 2, 6), facing(Ring.CANVAS.get().defaultBlockState(), Direction.NORTH));
                level.setBlockAndUpdate(o.offset(-5, 0, 3), facing(Ring.EASEL.get().defaultBlockState(), Direction.NORTH));
                level.setBlockAndUpdate(o.offset(-2, 0, 3), facing(Ring.PLINTH.get().defaultBlockState(), Direction.NORTH));
                level.setBlockAndUpdate(o.offset(-2, 1, 3), facing(Ring.HEADS.get().defaultBlockState(), Direction.NORTH));
                level.setBlockAndUpdate(o.offset(1, 0, 3), facing(Ring.PLINTH.get().defaultBlockState(), Direction.NORTH));
                level.setBlockAndUpdate(o.offset(1, 1, 3), facing(Ring.BONES.get().defaultBlockState(), Direction.NORTH));
                CorridorDoor door = Ring.CORRIDOR_DOOR.get().create(level);
                door.moveTo(o.getX() + 4.5, o.getY(), o.getZ() + 3.5, 180, 0);
                level.addFreshEntity(door);
                look(p, new Vec3(o.getX() + 0.5, o.getY() + 2.2, o.getZ() - 6.5), new Vec3(o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 5));
                log("looks: gallery built, door at " + door.position());
            });
        }
        if (w == 340) grab(mc, shot + "_gallery");
        if (w == 342) onServer(server, p -> {
            BlockPos o = BlockPos.containing(origin);
            look(p, new Vec3(o.getX() + 2.5, o.getY() + 1.8, o.getZ() - 1.0), new Vec3(o.getX() + 4.5, o.getY() + 1.2, o.getZ() + 3.5));
        });
        if (w == 360) grab(mc, shot + "_door_shut");
        if (w == 362) onServer(server, p -> p.serverLevel().getEntitiesOfClass(CorridorDoor.class, p.getBoundingBox().inflate(20)).forEach(d -> d.setOpen(true)));
        if (w == 380) grab(mc, shot + "_door_open");
        if (w == 382) onServer(server, p -> {
            BlockPos o = BlockPos.containing(origin);
            look(p, new Vec3(o.getX() - 2.5, o.getY() + 1.9, o.getZ() - 0.5), new Vec3(o.getX() - 3.5, o.getY() + 1.0, o.getZ() + 3.5));
        });
        if (w == 398) grab(mc, shot + "_props");
        // the cast among it, and the hotbar
        if (w == 400) onServer(server, p -> {
            var level = p.serverLevel();
            BlockPos o = BlockPos.containing(origin);
            Rufo r = Ring.RUFO.get().create(level);
            r.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 1.0, 180, 0);
            r.setNoAi(true);
            r.yHeadRot = r.yBodyRot = 180;
            level.addFreshEntity(r);
            for (int i = 0; i < 2; i++) {
                FauvistStudent s = Ring.STUDENT.get().create(level);
                s.setVariant(i == 0 ? 0 : 3);
                s.moveTo(o.getX() + (i == 0 ? -1.8 : 2.8), o.getY(), o.getZ() + 1.4, 180, 0);
                s.setNoAi(true);
                s.yHeadRot = s.yBodyRot = 180;
                level.addFreshEntity(s);
            }
            p.getInventory().clearContent();
            ItemStack[] bar = {new ItemStack(Ring.BLOOD_BRUSH.get()), Ring.ring(1), Ring.ring(2), Ring.ring(3), new ItemStack(Ring.JACKET.get()),
                    new ItemStack(Ring.TROUSERS.get()), new ItemStack(Ring.SHOES.get()), new ItemStack(Ring.CANVAS.get()), new ItemStack(Ring.EASEL.get())};
            for (int i = 0; i < bar.length; i++) p.getInventory().setItem(i, bar[i]);
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Ring.JACKET.get()));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Ring.TROUSERS.get()));
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Ring.SHOES.get()));
            p.getInventory().selected = 0;
            look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.9, o.getZ() - 4.5), new Vec3(o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 2));
        });
        if (w == 425) grab(mc, shot + "_cast");
        if (w == 427) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (w == 445) grab(mc, shot + "_player_world");
        if (w == 447) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 465) {
            grab(mc, shot + "_firstperson");
            log("looks done");
        }
    }

    // ------------------------------------------------------------------ paint

    static BlockPos at(int dx, int dy, int dz) {
        return BlockPos.containing(origin).offset(dx, dy, dz);
    }

    static com.slop.projectminecraft.ring.CanvasBlockEntity canvas(ServerPlayer p, BlockPos pos) {
        return (com.slop.projectminecraft.ring.CanvasBlockEntity) p.serverLevel().getBlockEntity(pos);
    }

    /** A landscape: hills, a tree, a path, and a sun in vivid (warden) blood. */
    static int[] landscape() {
        int[] px = new int[1024];
        for (int y = 0; y < 32; y++)
            for (int x = 0; x < 32; x++) {
                int i = y * 32 + x, c = 0;
                double hill = 21 + 3 * Math.sin(x / 5.0);
                if (y > hill) c = 0x3E9A2E;
                if (y > hill + 1 && Math.abs(x - 18 - (y - 22) * 0.8) < 1.6) c = 0x5E1414;
                if (Math.hypot(x - 23, y - 8) < 5.2) c = 0x0E8C9C;
                if (x >= 6 && x <= 8 && y >= 13 && y <= hill + 1) c = 0x14142E;
                if (Math.hypot(x - 7, y - 11) < 4.6) c = 0x7A2E9E;
                px[i] = c;
            }
        return px;
    }

    static int[] scribble() {
        java.util.Random r = new java.util.Random(7);
        int[] cols = {0x3E9A2E, 0x5E1414, 0x14142E, 0x7A2E9E, 0xE4DECB};
        int[] px = new int[1024];
        for (int i = 0; i < 1024; i++) if (r.nextFloat() < 0.33f) px[i] = cols[r.nextInt(cols.length)];
        return px;
    }

    static void grades(ServerPlayer p, String what, BlockPos pos) {
        var d = canvas(p, pos).data();
        var r = d.result;
        log("paint: " + what + " '" + d.title + "' by " + d.author + " painted " + d.painted() + (r == null ? " unjudged" : " -> "
                + com.slop.projectminecraft.ring.Grading.GRADES[r.grade()] + " (cov " + r.coverage() + " col " + r.colours() + " str " + r.structure()
                + " rare " + r.rare() + " = " + r.total() + (r.plagiarised() ? ", COPY" : "") + ")"));
    }

    private static void paint(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 2) {
            mc.setScreen(null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            onServer(server, p -> {
                var level = p.serverLevel();
                p.getInventory().clearContent();
                origin = p.position().add(40, 0, 0);
                BlockPos o = at(0, 0, 0);
                for (int x = -6; x <= 6; x++)
                    for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(o.offset(x, y, 4), Blocks.WHITE_CONCRETE.defaultBlockState());
                for (int x = -6; x <= 6; x++)
                    for (int z = -3; z <= 4; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                for (int dx : new int[]{-3, -1, 3}) level.setBlockAndUpdate(at(dx, 1, 3), facing(Ring.CANVAS.get().defaultBlockState(), Direction.NORTH));
                level.setBlockAndUpdate(at(1, 0, 3), facing(Ring.EASEL.get().defaultBlockState(), Direction.NORTH));
                ItemStack brush = new ItemStack(Ring.BLOOD_BRUSH.get());
                for (int c : new int[]{0x3E9A2E, 0x5E1414, 0x14142E, 0x7A2E9E, 0xE4DECB})
                    com.slop.projectminecraft.ring.Blood.add(brush, c, false, 64);
                com.slop.projectminecraft.ring.Blood.add(brush, 0x0E8C9C, true, 64);
                p.setItemSlot(EquipmentSlot.MAINHAND, brush);
                look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.9, o.getZ() - 2.6), new Vec3(o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 3.5));
                log("paint: brush has " + com.slop.projectminecraft.ring.Blood.paints(brush));
            });
        }
        if (w == 10) onServer(server, p -> {
            canvas(p, at(-3, 1, 3)).paint(p, landscape());
            canvas(p, at(-3, 1, 3)).sign(p, "Hill with a Warden Sun");
            canvas(p, at(-1, 1, 3)).paint(p, scribble());
            canvas(p, at(-1, 1, 3)).sign(p, "Static");
            canvas(p, at(1, 0, 3)).paint(p, landscape());
            canvas(p, at(1, 0, 3)).sign(p, "Totally Mine");
            int[] half = landscape();
            for (int i = 512; i < 1024; i++) half[i] = 0;
            canvas(p, at(3, 1, 3)).paint(p, half);
            grades(p, "landscape", at(-3, 1, 3));
            grades(p, "scribble", at(-1, 1, 3));
            grades(p, "copy on the easel", at(1, 0, 3));
            grades(p, "unsigned", at(3, 1, 3));
            var item = canvas(p, at(-3, 1, 3)).data().toItem();
            log("paint: item " + item.getHoverName().getString() + ", signed " + com.slop.projectminecraft.ring.CanvasData.of(item).signed);
        });
        if (w == 40) grab(mc, shot + "_wall");
        if (w == 42) onServer(server, p -> {
            BlockPos o = at(0, 0, 0);
            look(p, new Vec3(o.getX() - 2.0, o.getY() + 1.7, o.getZ() + 1.2), new Vec3(o.getX() - 2.0, o.getY() + 1.5, o.getZ() + 3.5));
        });
        if (w == 60) grab(mc, shot + "_close");
        if (w == 62) onServer(server, p -> {
            BlockPos o = at(0, 0, 0);
            look(p, new Vec3(o.getX() + 1.5, o.getY() + 1.6, o.getZ() + 0.6), new Vec3(o.getX() + 1.5, o.getY() + 1.1, o.getZ() + 3.4));
        });
        if (w == 80) grab(mc, shot + "_easel");
        // the painting screen on the half-done canvas, then the judged landscape's
        if (w == 82) mc.setScreen(new com.slop.projectminecraft.client.ring.CanvasScreen(at(3, 1, 3)));
        if (w == 100) grab(mc, shot + "_screen");
        if (w == 102) mc.setScreen(new com.slop.projectminecraft.client.ring.CanvasScreen(at(-3, 1, 3)));
        if (w == 120) grab(mc, shot + "_judged");
        if (w == 122) mc.setScreen(new com.slop.projectminecraft.client.ring.CanvasScreen(at(-1, 1, 3)));
        if (w == 140) grab(mc, shot + "_judged_scribble");
        // the brush on a zombie: Rouge three times opens a Bleed, and it takes the zombie's blood
        if (w == 142) {
            mc.setScreen(null);
            onServer(server, p -> {
                var level = p.serverLevel();
                level.getServer().getWorldData().setDifficulty(Difficulty.NORMAL);
                ItemStack brush = p.getMainHandItem();
                var paints = com.slop.projectminecraft.ring.Blood.paints(brush);
                for (int i = 0; i < paints.size(); i++) if (paints.get(i).rgb() == 0x5E1414) com.slop.projectminecraft.ring.Blood.set(brush, paints, i);
                p.setGameMode(GameType.SURVIVAL);
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                BlockPos o = at(0, 0, 0);
                z.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 180, 0);
                z.setNoAi(true);
                z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
                z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                z.setHealth(200);
                level.addFreshEntity(z);
                look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.62, o.getZ() - 1.6), new Vec3(o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5));
            });
        }
        for (int k = 0; k < 3; k++) {
            if (w == 150 + k * 14) onServer(server, p -> {
                var z = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, p.getBoundingBox().inflate(6)).stream().findFirst().orElse(null);
                if (z == null) return;
                p.resetAttackStrengthTicker();
                p.attack(z);
                var cur = com.slop.projectminecraft.ring.Blood.current(p.getMainHandItem());
                log("paint: hit zombie, rouge " + z.getPersistentData().getInt("pm_rouge") + ", bleed " + z.hasEffect(com.slop.projectminecraft.abno.DarkFlame.BLEED)
                        + ", red units " + (cur == null ? 0 : cur.units()) + ", bloods " + com.slop.projectminecraft.ring.Blood.paints(p.getMainHandItem()).size());
            });
        }
        if (w == 196) grab(mc, shot + "_hud");
        if (w == 200) onServer(server, p -> {
            var z = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, p.getBoundingBox().inflate(6)).stream().findFirst().orElse(null);
            if (z == null) return;
            z.setHealth(1);
            p.resetAttackStrengthTicker();
            p.attack(z);
            log("paint: killed zombie, brush " + com.slop.projectminecraft.ring.Blood.paints(p.getMainHandItem()));
        });
        if (w == 230) {
            onServer(server, p -> p.setGameMode(GameType.CREATIVE));
            log("paint done");
        }
    }

    // ------------------------------------------------------------------ critique

    static void ring(ServerPlayer p, String what) {
        log("critique: " + what + ": coils " + com.slop.projectminecraft.ring.Membership.coils(p) + ", fails " + com.slop.projectminecraft.ring.Membership.fails(p)
                + ", ring in inventory " + com.slop.projectminecraft.ring.Membership.wearing(p) + ", passes " + p.getInventory().countItem(Ring.CORRIDOR_PASS.get())
                + ", bloods " + com.slop.projectminecraft.ring.Blood.paints(p.getMainHandItem()).size());
    }

    static void students(ServerPlayer p, int w) {
        var list = p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(40));
        StringBuilder b = new StringBuilder("critique: w" + w + " students " + list.size());
        for (FauvistStudent s : list)
            b.append(String.format(" [v%d anim %d at %.1f,%.1f target %s]", s.variant(), s.anim(), s.getX() - origin.x, s.getZ() - origin.z,
                    s.getTarget() == null ? "-" : s.getTarget().getName().getString()));
        b.append(" doors ").append(p.serverLevel().getEntitiesOfClass(CorridorDoor.class, p.getBoundingBox().inflate(40)).size());
        log(b.toString());
    }

    private static void critique(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 2) {
            mc.setScreen(null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            onServer(server, p -> {
                var level = p.serverLevel();
                p.setGameMode(GameType.CREATIVE);
                p.getInventory().clearContent();
                level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
                origin = p.position().add(80, 0, 0);
                BlockPos o = at(0, 0, 0);
                for (int x = -7; x <= 7; x++)
                    for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(o.offset(x, y, 4), Blocks.WHITE_CONCRETE.defaultBlockState());
                for (int x = -7; x <= 7; x++)
                    for (int z = -7; z <= 4; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                level.setBlockAndUpdate(at(-2, 1, 3), facing(Ring.CANVAS.get().defaultBlockState(), Direction.NORTH));
                level.setBlockAndUpdate(at(4, 1, 3), facing(Ring.CANVAS.get().defaultBlockState(), Direction.NORTH));
                ItemStack brush = new ItemStack(Ring.BLOOD_BRUSH.get());
                for (int c : new int[]{0x3E9A2E, 0x5E1414, 0x14142E, 0x7A2E9E, 0xE4DECB})
                    com.slop.projectminecraft.ring.Blood.add(brush, c, false, 64);
                com.slop.projectminecraft.ring.Blood.add(brush, 0x0E8C9C, true, 64);
                p.setItemSlot(EquipmentSlot.MAINHAND, brush);
                com.slop.projectminecraft.ring.Membership.reset(p);
                // the landscape, mirrored (a new piece, not a copy of the paint stop's)
                int[] src = landscape(), px = new int[1024];
                for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) px[y * 32 + x] = src[y * 32 + 31 - x];
                canvas(p, at(-2, 1, 3)).paint(p, px);
                canvas(p, at(-2, 1, 3)).sign(p, "Warden Sun, Evening");
                grades(p, "to be critiqued", at(-2, 1, 3));
                log("critique: awaiting " + canvas(p, at(-2, 1, 3)).awaiting() + ", hurried " + com.slop.projectminecraft.ring.Critique.hurry(p));
                ring(p, "before");
                look(p, new Vec3(o.getX() - 1.0, o.getY() + 2.3, o.getZ() - 4.6), new Vec3(o.getX() - 0.8, o.getY() + 1.0, o.getZ() + 2.0));
            });
        }
        if (w >= 20 && w <= 400 && w % 10 == 0) {
            grab(mc, shot + String.format("_a%03d", w));
            onServer(server, p -> students(p, w));
        }
        if (w == 405) onServer(server, p -> {
            ring(p, "after the A");
            grades(p, "critiqued", at(-2, 1, 3));
            log("critique: still awaiting " + canvas(p, at(-2, 1, 3)).awaiting());
        });
        // a third fail: they come to execute
        if (w == 410) onServer(server, p -> {
            BlockPos o = at(0, 0, 0);
            canvas(p, at(4, 1, 3)).paint(p, scribble());
            canvas(p, at(4, 1, 3)).sign(p, "Static Again");
            com.slop.projectminecraft.ring.Membership.setFails(p, 2);
            com.slop.projectminecraft.ring.Membership.setCoils(p, 0);
            p.getInventory().clearOrCountMatchingItems(s -> s.is(Ring.THE_RING.get()), -1, p.inventoryMenu.getCraftSlots());
            com.slop.projectminecraft.ring.Critique.hurry(p);
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 30, 2));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 30, 4));
            look(p, new Vec3(o.getX() + 4.0, o.getY() + 2.3, o.getZ() - 4.6), new Vec3(o.getX() + 4.2, o.getY() + 1.0, o.getZ() + 2.0));
            ring(p, "before the F");
        });
        if (w >= 430 && w <= 980 && w % 10 == 0) {
            grab(mc, shot + String.format("_b%03d", w));
            onServer(server, p -> {
                students(p, w);
                if (w % 40 == 0) log("critique: player hp " + p.getHealth() + ", rouge " + p.getPersistentData().getInt("pm_rouge") + ", bleu "
                        + p.getPersistentData().getInt("pm_bleu"));
            });
        }
        if (w == 990) onServer(server, p -> {
            ring(p, "after the F");
            p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            p.setGameMode(GameType.CREATIVE);
            log("critique done");
        });
    }

    // ------------------------------------------------------------------ the Students' moves, at a dummy

    static final int[] MOVES = {FauvistStudent.BEAR_S1, FauvistStudent.BEAR_S2, FauvistStudent.BEAR_S3, FauvistStudent.BIRD_S1, FauvistStudent.BIRD_S2,
            FauvistStudent.BIRD_S3};
    static final int[] MOVE_T = {FauvistStudent.S1_T, FauvistStudent.S2_T, FauvistStudent.BEAR_S3_T, FauvistStudent.BIRD_S1_T, FauvistStudent.BIRD_S2_T,
            FauvistStudent.BIRD_S3_T};
    static final String[] MOVE_N = {"bear_wildstroke", "bear_dessin", "bear_unfurl", "bird_artwork", "bird_brisk", "bird_finishing"};

    private static void moves(Minecraft mc, MinecraftServer server, int w, String shot) {
        int at = 4;
        if (w == 0) mc.options.hideGui = true;
        for (int m = 0; m < MOVES.length; m++) {
            int km = m, start = at, len = MOVE_T[m];
            if (w == start - 4) onServer(server, p -> {
                var level = p.serverLevel();
                level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.CREATIVE);
                p.getInventory().clearContent();
                if (km == 0) origin = p.position().add(120, 0, 0);
                p.removeAllEffects();
                BlockPos o = at(0, 0, 0);
                if (km == 0) for (int x = -8; x <= 8; x++)
                    for (int z = -8; z <= 12; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                var g = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
                g.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 4.5, 180, 0);
                g.setNoAi(true);
                g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(2000);
                g.setHealth(2000);
                level.addFreshEntity(g);
                FauvistStudent s = Ring.STUDENT.get().create(level);
                s.setVariant(km < 3 ? 0 : 3);
                s.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 1.5, 0, 0);
                s.yHeadRot = s.yBodyRot = 0;
                s.tourHold = true;
                level.addFreshEntity(s);
                s.setTarget(g);
                look(p, new Vec3(o.getX() - 4.0, o.getY() + 1.7, o.getZ() + 3.0), new Vec3(o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 3.0));
                log("moves: " + MOVE_N[km] + " golem hp " + g.getHealth());
            });
            if (w == start) onServer(server, p -> {
                FauvistStudent s = p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
                if (s != null) s.start(MOVES[km]);
            });
            if (w >= start && w <= start + len + 2 && (w - start) % 2 == 0) grab(mc, shot + "_" + MOVE_N[m] + String.format("_%03d", w - start));
            if (w == start + len + 4) onServer(server, p -> {
                var g = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, p.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
                if (g != null) log("moves: " + MOVE_N[km] + ": golem took " + (2000 - g.getHealth()) + ", " + paint(g) + ", bleed " + g.hasEffect(com.slop.projectminecraft.abno.DarkFlame.BLEED));
            });
            at += len + 12;
        }
        if (w == at) {
            mc.options.hideGui = false;
            log("moves done (" + at + ")");
        }
    }

    // ------------------------------------------------------------------ the Corridor and the museum

    static com.slop.projectminecraft.ring.Corridor.Members members(ServerPlayer p) {
        return com.slop.projectminecraft.ring.Corridor.Members.get(p.server);
    }

    /** A point in the player's wing (relative to its centre). */
    static Vec3 wing(ServerPlayer p, double x, double y, double z) {
        int slot = com.slop.projectminecraft.ring.CorridorBuild.wingOf(p.blockPosition());
        BlockPos c = com.slop.projectminecraft.ring.Corridor.center(Math.max(1, slot));
        return new Vec3(c.getX() + x, y, c.getZ() + z);
    }

    static void corridorLog(ServerPlayer p, String what) {
        var level = p.serverLevel();
        int slot = com.slop.projectminecraft.ring.CorridorBuild.wingOf(p.blockPosition());
        String wingInfo = slot < 0 ? "" : ", wing " + slot + " " + com.slop.projectminecraft.ring.Corridor.worthLog(level, slot)
                + ", students " + level.getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(60)).size()
                + ", rufos " + level.getEntitiesOfClass(com.slop.projectminecraft.ring.Rufo.class, p.getBoundingBox().inflate(80)).size()
                + ", doors " + level.getEntitiesOfClass(CorridorDoor.class, p.getBoundingBox().inflate(80)).size();
        log("corridor: " + what + ": dim " + level.dimension().location() + String.format(" at %.1f %.1f %.1f", p.getX(), p.getY(), p.getZ()) + wingInfo
                + ", coils " + com.slop.projectminecraft.ring.Membership.coils(p) + ", pieces " + com.slop.projectminecraft.ring.Membership.pieces(p)
                + ", passes " + p.getInventory().countItem(Ring.CORRIDOR_PASS.get()) + ", hp " + p.getHealth());
    }

    private static void corridor(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 2) {
            mc.setScreen(null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            onServer(server, p -> {
                var level = p.serverLevel();
                p.setGameMode(GameType.CREATIVE);
                p.getInventory().clearContent();
                p.removeAllEffects();
                level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, p.getBoundingBox().inflate(80), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
                origin = p.position().add(160, 0, 0);
                BlockPos o = at(0, 0, 0);
                for (int x = -5; x <= 5; x++) for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(o.offset(x, y, 4), Blocks.STONE_BRICKS.defaultBlockState());
                for (int x = -5; x <= 5; x++) for (int z = -6; z <= 3; z++) {
                    level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y <= 4; y++) level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
                // a member with one more A piece than coils (for Rufo), the members' wall stocked
                com.slop.projectminecraft.ring.Membership.reset(p);
                com.slop.projectminecraft.ring.Membership.setCoils(p, 1);
                com.slop.projectminecraft.ring.Membership.setPieces(p, 1);
                p.getInventory().add(1, Ring.ring(1));
                var mine = new com.slop.projectminecraft.ring.CanvasData();
                System.arraycopy(landscape(), 0, mine.px, 0, 1024);
                mine.signed = mine.judged = true;
                mine.title = "Warden Sun";
                mine.author = p.getGameProfile().getName();
                mine.result = com.slop.projectminecraft.ring.Grading.judge(mine.px, mine.vivid);
                members(p).add(p, mine);
                var r = net.minecraft.util.RandomSource.create(42);
                for (int i = 0; i < 5; i++) members(p).add(p, com.slop.projectminecraft.ring.Fauvism.piece(r));
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Ring.CORRIDOR_PASS.get(), 2));
                look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.7, o.getZ() - 4.5), new Vec3(o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 4));
                corridorLog(p, "start");
            });
        }
        // the pass, used on the wall
        if (w == 10) onServer(server, p -> {
            BlockPos o = at(0, 0, 0);
            BlockPos wall = o.offset(0, 0, 4);
            var ctx = new net.minecraft.world.item.context.UseOnContext(p, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(wall).add(0, 0, -0.5), Direction.NORTH, wall, false));
            p.setGameMode(GameType.SURVIVAL);
            var res = p.getMainHandItem().useOn(ctx);
            log("corridor: pass used: " + res + ", doors " + p.serverLevel().getEntitiesOfClass(CorridorDoor.class, p.getBoundingBox().inflate(10)).size());
            corridorLog(p, "door open");
        });
        if (w >= 8 && w <= 50 && w % 6 == 2) grab(mc, shot + String.format("_a%03d", w));
        // through it
        if (w == 56) onServer(server, p -> {
            var doors = p.serverLevel().getEntitiesOfClass(CorridorDoor.class, p.getBoundingBox().inflate(10));
            if (!doors.isEmpty()) p.teleportTo(doors.get(0).getX(), doors.get(0).getY(), doors.get(0).getZ());
        });
        if (w == 66) onServer(server, p -> {
            corridorLog(p, "arrived");
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        });
        double F = com.slop.projectminecraft.ring.Corridor.FLOOR;
        // the views: down the corridor, the gallery, the members' wall, the east wall, the atelier, the hall
        Object[][] views = {
                {80, 0.5, F + 2.6, 42.5, 0.5, F + 2.2, 26.0, "b"},
                {100, 0.5, F + 4.5, 23.5, 0.5, F + 2.0, -10.0, "c"},
                {120, -7.0, F + 3.0, 13.0, -15.0, F + 3.2, 13.0, "d"},
                {140, 8.0, F + 2.8, 4.0, 15.0, F + 3.0, 4.0, "e"},
                {160, -8.5, F + 2.8, -5.0, -13.5, F + 2.4, -8.5, "f"},
                {220, 0.5, F + 4.0, -17.0, 0.5, F + 3.4, -33.5, "h"}};
        for (Object[] v : views) {
            int at = (int) v[0];
            if (w == at) onServer(server, p -> look(p, wing(p, (double) v[1], (double) v[2], (double) v[3]), wing(p, (double) v[4], (double) v[5], (double) v[6])));
            if (w == at + 8) grab(mc, shot + "_" + v[7]);
        }
        if (w == 118) onServer(server, p -> corridorLog(p, "gallery"));
        // the atelier's trades
        if (w == 180) onServer(server, p -> {
            look(p, wing(p, -10.5, F + 2.6, -8.5), wing(p, -13.5, F + 2.4, -8.5));
            var a = com.slop.projectminecraft.ring.Corridor.atelier(p.serverLevel(), com.slop.projectminecraft.ring.CorridorBuild.wingOf(p.blockPosition()));
            log("corridor: atelier " + (a == null ? "missing" : "trades " + a.getOffers().size()));
            if (a != null) a.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        if (w == 196) grab(mc, shot + "_g");
        if (w == 204) onServer(server, p -> p.closeContainer());
        if (w == 206) mc.setScreen(null);
        // Rufo receives a member: the second coil
        if (w == 250) onServer(server, p -> {
            var level = p.serverLevel();
            int slot = com.slop.projectminecraft.ring.CorridorBuild.wingOf(p.blockPosition());
            var r = com.slop.projectminecraft.ring.Corridor.hallRufo(level, slot);
            look(p, wing(p, 0.5, F + 2.6, -27.0), wing(p, 0.5, F + 3.4, -33.5));
            log("corridor: hall rufo " + (r == null ? "missing" : String.format("at %.1f %.1f", r.getX() - wing(p, 0, 0, 0).x, r.getZ() - wing(p, 0, 0, 0).z)));
            p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            if (r != null) r.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        if (w >= 254 && w <= 290 && w % 6 == 0) grab(mc, shot + String.format("_i%03d", w));
        if (w == 300) onServer(server, p -> {
            corridorLog(p, "after Rufo");
            int coils = 0;
            for (ItemStack st : p.getInventory().items) if (st.is(Ring.THE_RING.get())) coils = Ring.coils(st);
            log("corridor: ring item coils " + coils);
            // talk again: not enough pieces for a third
            var r = com.slop.projectminecraft.ring.Corridor.hallRufo(p.serverLevel(), com.slop.projectminecraft.ring.CorridorBuild.wingOf(p.blockPosition()));
            if (r != null) r.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        // and out the way we came
        if (w == 320) onServer(server, p -> {
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setGameMode(GameType.SURVIVAL);
            Vec3 exit = wing(p, 0.5, F + 1, 44.5);
            p.teleportTo(exit.x, exit.y, exit.z);
        });
        if (w == 330) onServer(server, p -> {
            corridorLog(p, "back out");
            BlockPos o = at(0, 0, 0);
            look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.7, o.getZ() - 4.5), new Vec3(o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 4));
        });
        if (w >= 332 && w <= 380 && w % 8 == 4) grab(mc, shot + String.format("_j%03d", w));
        if (w == 400) onServer(server, p -> corridorLog(p, "door gone?"));
        // a second visit: the wing is still there (not rebuilt), the ring opens the door without a pass
        if (w == 420) onServer(server, p -> {
            BlockPos wall = at(0, 0, 4);
            p.setItemSlot(EquipmentSlot.MAINHAND, p.getInventory().items.stream().filter(st -> st.is(Ring.THE_RING.get())).findFirst().orElse(ItemStack.EMPTY).copy());
            var ctx = new net.minecraft.world.item.context.UseOnContext(p, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(wall).add(0, 0, -0.5), Direction.NORTH, wall, false));
            log("corridor: ring used: " + p.getMainHandItem().useOn(ctx));
        });
        if (w == 440) onServer(server, p -> {
            var doors = p.serverLevel().getEntitiesOfClass(CorridorDoor.class, p.getBoundingBox().inflate(10));
            log("corridor: doors by the wall " + doors.size());
            if (!doors.isEmpty()) p.teleportTo(doors.get(0).getX(), doors.get(0).getY(), doors.get(0).getZ());
        });
        if (w == 460) onServer(server, p -> corridorLog(p, "second visit"));
        if (w == 590) log("corridor done");
    }

    private static void vandal(Minecraft mc, MinecraftServer server, int w, String shot) {
        double F = com.slop.projectminecraft.ring.Corridor.FLOOR;
        if (w == 2) onServer(server, p -> {
            if (!com.slop.projectminecraft.ring.Corridor.inCorridor(p.level())) com.slop.projectminecraft.ring.Corridor.enter(p, null);
        });
        if (w == 10) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            onServer(server, p -> {
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 60, 3));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 60, 4));
                look(p, wing(p, 3.5, F + 2.62, 10.0), wing(p, 7.5, F + 2.5, 13.5));
                corridorLog(p, "vandal start");
            });
        }
        // break exhibits until the alarm
        if (w >= 20 && w <= 200 && w % 4 == 0) onServer(server, p -> {
            int slot = com.slop.projectminecraft.ring.CorridorBuild.wingOf(p.blockPosition());
            if (slot < 0 || com.slop.projectminecraft.ring.Corridor.alarmed(slot)) return;
            BlockPos c = com.slop.projectminecraft.ring.Corridor.center(slot);
            int[][] targets = {{7, 2, 13}, {7, 1, 13}, {7, 2, 6}, {7, 1, 6}, {7, 2, 20}, {7, 1, 20}, {-7, 2, 13}, {-7, 1, 13}, {-7, 2, 6}, {-7, 1, 6},
                    {-7, 2, 20}, {-7, 1, 20}, {7, 2, -1}, {7, 1, -1}, {-7, 2, -1}, {-7, 1, -1}, {0, 4, 4}, {0, 3, 4}, {0, 2, 4}, {15, 2, 2}, {15, 2, 4},
                    {15, 2, 8}, {15, 2, 10}, {15, 2, 14}, {15, 2, 16}, {7, 2, -8}, {7, 1, -8}, {-7, 2, -8}, {-7, 1, -8}};
            for (int[] t : targets) {
                BlockPos at = new BlockPos(c.getX() + t[0], (int) F + t[1], c.getZ() + t[2]);
                if (p.serverLevel().getBlockState(at).isAir()) continue;
                p.gameMode.destroyBlock(at);
                log("vandal: broke " + p.serverLevel().getBlockState(at) + " at " + t[0] + "," + t[1] + "," + t[2] + ": " + com.slop.projectminecraft.ring.Corridor.worthLog(p.serverLevel(), slot));
                return;
            }
        });
        if (w >= 20 && w <= 470 && w % 5 == 0) {
            onServer(server, p -> {
                // keep the camera on whatever's coming: Rufo, else a Student, else the plinths
                var level = p.serverLevel();
                net.minecraft.world.entity.Entity t = level.getEntitiesOfClass(com.slop.projectminecraft.ring.Rufo.class, p.getBoundingBox().inflate(40)).stream().findFirst()
                        .map(e -> (net.minecraft.world.entity.Entity) e)
                        .orElse(level.getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(40), s -> s.getTarget() == p).stream().findFirst().orElse(null));
                if (t != null) look(p, p.getEyePosition(), t.position().add(0, 1.2, 0));
                if (w % 20 == 0) corridorLog(p, "w" + w);
            });
            grab(mc, shot + String.format("_v%03d", w));
        }
        if (w == 475) onServer(server, p -> {
            corridorLog(p, "vandal end");
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            com.slop.projectminecraft.ring.Corridor.leave(p);
            log("vandal done");
        });
    }

    // ------------------------------------------------------------------ Rufo

    static final String[] RUFO_MOVES = {"primary", "overpaint", "primal", "critique", "mask", "burst", "death"};
    static final int[] RUFO_T = {com.slop.projectminecraft.ring.Rufo.PRIMARY_T, com.slop.projectminecraft.ring.Rufo.OVERPAINT_T,
            com.slop.projectminecraft.ring.Rufo.PRIMAL_T, com.slop.projectminecraft.ring.Rufo.CRITIQUE_T, com.slop.projectminecraft.ring.Rufo.MASK_T,
            com.slop.projectminecraft.ring.Rufo.BURST_T, com.slop.projectminecraft.ring.Rufo.DEATH_T};

    static String paint(net.minecraft.world.entity.LivingEntity e) {
        return "rouge " + com.slop.projectminecraft.ring.RingEffects.stacks(e, com.slop.projectminecraft.ring.RingEffects.ROUGE)
                + ", bleu " + com.slop.projectminecraft.ring.RingEffects.stacks(e, com.slop.projectminecraft.ring.RingEffects.BLEU)
                + ", touche " + e.hasEffect(com.slop.projectminecraft.ring.RingEffects.TOUCHE)
                + ", palette " + com.slop.projectminecraft.ring.RingEffects.stacks(e, com.slop.projectminecraft.ring.RingEffects.PALETTE)
                + ", sinking " + e.hasEffect(com.slop.projectminecraft.abno.siltcurrent.SiltEffects.SINKING);
    }

    @org.jetbrains.annotations.Nullable
    static com.slop.projectminecraft.ring.Rufo rufo(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.ring.Rufo.class, p.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
    }

    /** Each of her moves at an iron golem, from the side (frames every 2 ticks for the GIFs). */
    private static void rufoMoves(Minecraft mc, MinecraftServer server, int w, String shot) {
        int at = 46;     // (the arena's chunks load first: a move forced before then never reaches her)
        if (w == 0) {
            mc.options.hideGui = true;
            onServer(server, p -> {
                if (!p.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD))
                    p.teleportTo(p.server.overworld(), 0.5, -60, 0.5, 0, 0);
            });
        }
        if (w == 4) onServer(server, p -> {
            p.setGameMode(GameType.SPECTATOR);
            origin = new Vec3(Math.floor(p.getX()) + 200, Math.floor(p.getY()), Math.floor(p.getZ()));
            BlockPos o = at(0, 0, 0);
            look(p, new Vec3(o.getX() - 6.2, o.getY() + 1.8, o.getZ() + 4.0), new Vec3(o.getX() + 0.5, o.getY() + 1.1, o.getZ() + 4.0));
        });
        for (int m = 0; m < RUFO_MOVES.length; m++) {
            int km = m, start = at, len = RUFO_T[m];
            if (w == start - 5) onServer(server, p -> {
                var level = p.serverLevel();
                level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
                level.getEntitiesOfClass(com.slop.projectminecraft.ring.CorridorDoor.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.SPECTATOR);
                BlockPos o = at(0, 0, 0);
                if (km == 0) for (int x = -10; x <= 10; x++)
                    for (int z = -8; z <= 18; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                var g = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
                g.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 5.5, 180, 0);
                // stands still but can be thrown (a no-AI mob can't be moved at all; golems shrug off knockback)
                g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
                g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
                g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(2000);
                g.setHealth(2000);
                level.addFreshEntity(g);
                var r = Ring.RUFO.get().create(level);
                r.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
                r.yHeadRot = r.yBodyRot = 0;
                r.tourHold = true;
                if (km == 5) r.setMasked(true);
                level.addFreshEntity(r);
                boolean wide = km == 2 || km == 5;     // Déchaînement's leap, Burst Forth's runs
                double mid = km == 3 ? 6.0 : 4.0;     // Critique ends behind them: keep both in frame
                look(p, new Vec3(o.getX() - (wide ? 8.0 : 6.2), o.getY() + (wide ? 2.6 : 1.8), o.getZ() + mid),
                        new Vec3(o.getX() + 0.5, o.getY() + (wide ? 1.9 : 1.1), o.getZ() + mid));
                log("rufo_moves: " + RUFO_MOVES[km]);
            });
            if (w == start) onServer(server, p -> {
                var r = rufo(p);
                var g = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, p.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
                if (r != null) r.force(RUFO_MOVES[km], g);
            });
            if (w >= start && w <= start + len + 2 && (w - start) % 2 == 0) grab(mc, shot + "_" + RUFO_MOVES[m] + String.format("_%03d", w - start));
            if (w > start && w < start + len && (w - start) % 20 == 0) onServer(server, p -> {
                var r = rufo(p);
                if (r != null) log("rufo_moves: " + RUFO_MOVES[km] + " t" + (w - start) + " act " + r.act() + " at " + String.format("%.1f,%.1f,%.1f",
                        r.getX() - origin.x, r.getY() - origin.y, r.getZ() - origin.z) + " masked " + r.masked());
            });
            if (w == start + len + 4) onServer(server, p -> {
                var g = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, p.getBoundingBox().inflate(80)).stream().findFirst().orElse(null);
                if (g != null) log("rufo_moves: " + RUFO_MOVES[km] + ": golem took " + (g.getMaxHealth() - g.getHealth()) + ", " + paint(g) + ", bleed "
                        + g.hasEffect(com.slop.projectminecraft.abno.DarkFlame.BLEED));
                var items = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(80));
                if (!items.isEmpty()) log("rufo_moves: left behind " + items.stream().map(i -> i.getItem().toString()).toList());
            });
            at += len + 14;
        }
        if (w == at) {
            mc.options.hideGui = false;
            log("rufo_moves done (" + at + ")");
        }
    }

    /** A real fight with the player: her Students called, the mask at 70%, Burst Forth at 35%, her death, the cracked ring. */
    /** Rufo's rematch out in the world: three Students killed, her door, her; beaten again (no second card or vision); then
     *  called once more and left behind (she goes back through a door). Also: what Palette Vibrante counts for. */
    private static void hunt(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServer(server, p -> {
                var level = p.serverLevel();
                level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
                if (origin == Vec3.ZERO) origin = new Vec3(Math.floor(p.getX()) + 200, Math.floor(p.getY()), Math.floor(p.getZ()));
                BlockPos o = at(0, 0, 90);
                for (int x = -14; x <= 14; x++)
                    for (int z = -14; z <= 14; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.removeAllEffects();
                p.getInventory().clearContent();
                p.server.setDifficulty(Difficulty.NORMAL, true);
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 60, 4));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 60, 4));
                // they've had her vision, and the card's on them: beating her again leaves neither
                com.slop.projectminecraft.identity.Identity.markVision(p, com.slop.projectminecraft.identity.Identity.RING);
                p.getInventory().setItem(8, new ItemStack(Ring.RING_CARD.get()));     // (off the main hand: the invitation goes there)
                look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.62, o.getZ() - 6.5), new Vec3(o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 2.5));
                // Palette Vibrante counts as three kinds
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                z.moveTo(o.getX() + 6, o.getY(), o.getZ() + 6);
                level.addFreshEntity(z);
                z.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.slop.projectminecraft.abno.DarkFlame.BLEED, 200, 0));
                com.slop.projectminecraft.abno.siltcurrent.SiltEffects.sink(z, 3);
                z.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.slop.projectminecraft.ring.RingEffects.PALETTE, 200, 0));
                log("hunt: bleed + sinking + palette = " + com.slop.projectminecraft.ring.RingEffects.kinds(z) + " kinds (Burst needs "
                        + com.slop.projectminecraft.identity.RingKit.BURST_KINDS + ")");
                z.discard();
                for (int i = 0; i < 3; i++) {
                    FauvistStudent st = Ring.STUDENT.get().create(level);
                    st.moveTo(o.getX() - 3 + 3 * i + 0.5, o.getY(), o.getZ() + 4.5, 180, 0);
                    st.setVariant(i % 4);
                    level.addFreshEntity(st);
                }
            });
        }
        if (w == 20 || w == 30 || w == 40) onServer(server, p -> {
            var l = p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(30), FauvistStudent::isAlive);
            if (!l.isEmpty()) l.get(0).hurt(p.damageSources().playerAttack(p), 1000);
            log("hunt: killed a Student (" + l.size() + " were left)");
        });
        // killing her Students never brings her: the invitation does
        if (w == 100) onServer(server, p -> {
            log("hunt: after 3 Students killed, Rufos " + p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.ring.Rufo.class, p.getBoundingBox().inflate(70)).size()
                    + " (want 0)");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Ring.GALLERY_INVITATION.get(), 2));
            var r = p.getMainHandItem().use(p.serverLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
            log("hunt: broke an invitation's seal: " + r.getResult() + ", left " + p.getMainHandItem().getCount());
            p.getCooldowns().removeCooldown(Ring.GALLERY_INVITATION.get());
            var again = p.getMainHandItem().use(p.serverLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
            log("hunt: a second one straight after: " + again.getResult() + " (want FAIL)");
        });
        if (w > 60 && w % 4 == 0) onServer(server, p -> {
            var r = rufo(p);
            if (r != null && r.isAlive() && !r.isInvisible()) look(p, p.getEyePosition(), r.position().add(0, 1.3, 0));
        });
        if (w % 20 == 0 && w > 40) onServer(server, p -> {
            var r = rufo(p);
            log("hunt: w" + w + (r == null ? " no Rufo" : " Rufo act " + r.act() + " hp " + (int) r.getHealth() + " target " + (r.getTarget() == null ? "-" : r.getTarget().getName().getString()))
                    + ", doors " + p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.ring.CorridorDoor.class, p.getBoundingBox().inflate(70)).size()
                    + ", students " + p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(70)).size());
        });
        if (w == 230) onServer(server, p -> {
            var r = rufo(p);
            if (r == null) return;
            // (her Students step in front of blows for her: out of the way first)
            p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
            r.setHealth(r.getMaxHealth() * 0.3f);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 40, 30));
            r.invulnerableTime = 0;
            r.hurt(p.damageSources().playerAttack(p), r.getHealth() * 3 + 50);
            log("hunt: the last blow, act " + r.act());
        });
        if (w == 380) onServer(server, p -> {
            log("hunt: after her death, invitations on the ground " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(30),
                    i -> i.getItem().is(Ring.GALLERY_INVITATION.get())).stream().mapToInt(i -> i.getItem().getCount()).sum());
            log("hunt: after her death, cards on the ground " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(30),
                    i -> i.getItem().is(Ring.RING_CARD.get())).size() + " (want 0), cards held " + p.getInventory().countItem(Ring.RING_CARD.get()));
            p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(30)).forEach(net.minecraft.world.entity.Entity::discard);
            com.slop.projectminecraft.ring.RufoHunt.call(p, 1);
            log("hunt: called her again");
        });
        if (w == 450) onServer(server, p -> {
            p.teleportTo(p.getX(), p.getY(), p.getZ() - 62);
            log("hunt: ran 62 blocks off");
        });
        if (w >= 64 && w % 6 == 0 && w < 450) grab(mc, shot + String.format("_f%03d", w));
        if (w == 690) onServer(server, p -> {
            var l = p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.ring.Rufo.class, p.getBoundingBox().inflate(120), com.slop.projectminecraft.ring.Rufo::isAlive);
            log("hunt: Rufos left behind " + l.size() + " (want 0)");
            p.removeAllEffects();
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("hunt done");
        });
    }

    private static void rufoFight(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServer(server, p -> {
                var level = p.serverLevel();
                level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
                if (origin == Vec3.ZERO) origin = new Vec3(Math.floor(p.getX()) + 200, Math.floor(p.getY()), Math.floor(p.getZ()));
                BlockPos o = at(0, 0, 40);
                for (int x = -14; x <= 14; x++)
                    for (int z = -14; z <= 14; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.removeAllEffects();
                p.getInventory().clearContent();
                com.slop.projectminecraft.ring.Membership.setCoils(p, 2);
                com.slop.projectminecraft.ring.Membership.setCracked(p, false);
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Ring.BLOOD_BRUSH.get()));
                p.getInventory().add(Ring.ring(2));
                p.server.setDifficulty(Difficulty.NORMAL, true);     // (Peaceful zeroes mob damage to players)
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 60, 3));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 60, 4));
                look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.62, o.getZ() - 6.5), new Vec3(o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 2.5));
                var r = Ring.RUFO.get().create(level);
                r.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 3.5, 180, 0);
                level.addFreshEntity(r);
                r.setTarget(p);
                r.fight();
                log("rufo_fight: start, students " + level.getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(40)).size());
            });
        }
        if (w > 0 && w % 4 == 0) onServer(server, p -> {
            var r = rufo(p);
            if (r != null && r.isAlive() && !r.isInvisible()) look(p, p.getEyePosition(), r.position().add(0, 1.3, 0));
        });
        if (w % 20 == 0 && w > 0) onServer(server, p -> {
            var r = rufo(p);
            log("rufo_fight: w" + w + (r == null ? " gone" : " act " + r.act() + " hp " + (int) r.getHealth() + " masked " + r.masked()) + ", students "
                    + p.serverLevel().getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(40)).size() + ", player hp " + (int) p.getHealth()
                    + ", " + paint(p));
        });
        if (w == 60) onServer(server, p -> {
            var r = rufo(p);
            if (r != null) for (int i = 0; i < 4; i++) {
                r.invulnerableTime = 0;
                r.hurt(p.damageSources().playerAttack(p), 12);
            }
            log("rufo_fight: struck her 4x12 (students shield)");
        });
        if (w == 200) onServer(server, p -> {
            var r = rufo(p);
            if (r != null) r.setHealth(r.getMaxHealth() * 0.69f);
            log("rufo_fight: her health to 69%");
        });
        if (w == 400) onServer(server, p -> {
            var r = rufo(p);
            if (r != null) r.setHealth(r.getMaxHealth() * 0.34f);
            log("rufo_fight: her health to 34%");
        });
        if (w == 620) onServer(server, p -> {
            var r = rufo(p);
            if (r == null) return;
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 40, 30));
            r.invulnerableTime = 0;
            r.hurt(p.damageSources().playerAttack(p), r.getHealth() * 3 + 50);
            log("rufo_fight: the last blow, act " + r.act());
        });
        if (w >= 10 && w % 6 == 0) grab(mc, shot + String.format("_f%03d", w));
        if (w == 740) onServer(server, p -> {
            log("rufo_fight: cracked " + com.slop.projectminecraft.ring.Membership.cracked(p) + ", coils " + com.slop.projectminecraft.ring.Membership.coils(p)
                    + ", threads on the ground " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(30))
                    .stream().map(i -> i.getItem().toString()).toList() + ", ring item " + p.getInventory().items.stream()
                    .filter(i -> i.is(Ring.THE_RING.get())).map(i -> String.valueOf(i.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA))).toList());
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("rufo_fight done");
        });
    }

    static BlockState facing(BlockState s, Direction d) {
        return s.setValue(HorizontalDirectionalBlock.FACING, d);
    }

    // ------------------------------------------------------------------ the Ring Identity

    private static net.minecraft.world.entity.animal.IronGolem idBag;
    private static final List<net.minecraft.world.entity.animal.IronGolem> idSide = new ArrayList<>();
    private static Vec3 camPos = Vec3.ZERO, camLook = Vec3.ZERO;
    /** The moves filmed: {name, at, frames, golem distance, kinds of harm painted on first}. */
    private static final Object[][] ID_MOVES = {{"overpaint", 30, 40, 4.0, 0}, {"overpaint_back", 90, 46, 4.0, 4}, {"primary", 156, 50, 5.0, 5},
            {"brutal", 226, 76, 4.0, 2}, {"trimming", 322, 44, 3.0, 0}, {"critique", 386, 70, 3.0, 3}, {"burst", 476, 196, 4.0, 6}};

    static net.minecraft.world.entity.animal.IronGolem bagAt(ServerPlayer p, double x, double z) {
        var g = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.level());
        g.moveTo(origin.x + x, origin.y, origin.z + z, 180, 0);
        g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(2000);
        g.setHealth(2000);
        g.setPersistenceRequired();
        g.targetSelector.removeAllGoals(goal -> true);     // (a bag: it never hits back, so it can't toss you mid-move)
        p.level().addFreshEntity(g);
        return g;
    }

    /** Paints {@code n} kinds of harm onto a golem (Rouge, Bleu, Bleed, then plain ones: no fire to hide them in). */
    static void harm(ServerPlayer p, net.minecraft.world.entity.LivingEntity e, int n) {
        e.removeAllEffects();
        e.clearFire();
        if (n > 0) com.slop.projectminecraft.ring.RingEffects.paint(e, true, 1, p);
        if (n > 1) com.slop.projectminecraft.ring.RingEffects.paint(e, false, 1, p);
        if (n > 2) com.slop.projectminecraft.abno.Bleed.add(e, 1, 5, 200);
        if (n > 3) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN, 200, 0));
        if (n > 4) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 200, 0));
        if (n > 5) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 200, 0));
        if (n > 6) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200, 0));
    }

    static void idPlace(ServerPlayer p, double dist, int kinds) {
        if (idBag == null || !idBag.isAlive()) idBag = bagAt(p, 0.5, dist);
        p.teleportTo(p.serverLevel(), origin.x + 0.5, origin.y, origin.z + 0.5, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.setHealth(p.getMaxHealth());
        idBag.teleportTo(origin.x + 0.5, origin.y, origin.z + 0.5 + dist);
        idBag.setDeltaMovement(Vec3.ZERO);
        idBag.setHealth(idBag.getMaxHealth());
        harm(p, idBag, kinds);
        com.slop.projectminecraft.identity.RingKit.tourReady(p);
    }

    static void camAt(Vec3 at, Vec3 look) {
        camPos = at;
        camLook = look;
    }

    private static void viewFrom(Minecraft mc, boolean stand) {
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (!stand) {
            com.slop.projectminecraft.client.CinematicCamera.stop();
            return;
        }
        com.slop.projectminecraft.client.CinematicCamera.play(new com.slop.projectminecraft.client.CinematicCamera.Director() {
            public int duration() {
                return 100000;
            }

            public void frame(float t, com.slop.projectminecraft.client.CinematicCamera.Shot shot) {
                shot.lookAt(camPos, camLook);
                shot.letterbox = 0;
            }
        });
    }

    static String idLog(ServerPlayer p) {
        return "golem took " + (idBag == null ? "-" : String.format("%.1f", idBag.getMaxHealth() - idBag.getHealth())) + " (" + (idBag == null ? "" : paint(idBag))
                + ", kinds " + (idBag == null ? 0 : com.slop.projectminecraft.ring.RingEffects.kinds(idBag)) + "), you at "
                + String.format("%.1f, %.1f", p.getX() - origin.x, p.getZ() - origin.z) + " | " + com.slop.projectminecraft.identity.RingKit.debug(p);
    }

    /**
     * The Docent Identity: the card from Rufo synced and worn (tier III), then each move at a golem from the side (painted with
     * enough kinds of harm to open the next form), a counter taken twice, Burst Forth through three golems, the bear arm in first
     * person, the stance from the front, the HUD and the Mirror's Ring page.
     */
    private static void ringId(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) {
            mc.options.hideGui = true;
            onServer(server, p -> {
                if (!p.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD))
                    p.teleportTo(p.server.overworld(), 0.5, -60, 0.5, 0, 0);
                var level = p.serverLevel();
                level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
                origin = new Vec3(Math.floor(p.getX()) + 200, Math.floor(p.getY()), Math.floor(p.getZ()) - 60);
                BlockPos o = BlockPos.containing(origin);
                for (int x = -12; x <= 12; x++)
                    for (int z = -8; z <= 18; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_DIORITE.defaultBlockState());
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.removeAllEffects();
                p.getInventory().clearContent();
                p.server.setDifficulty(Difficulty.NORMAL, true);
                p.getInventory().add(new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                p.getInventory().add(Ring.ring(2));
                p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BREAD, 5));
                com.slop.projectminecraft.ring.Membership.setCoils(p, 2);
                var t = new net.minecraft.nbt.CompoundTag();
                t.putBoolean("pda", true);
                p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                var card = new ItemStack(Ring.RING_CARD.get());
                com.slop.projectminecraft.identity.Identity.markVision(p, com.slop.projectminecraft.identity.Identity.RING);
                boolean synced = com.slop.projectminecraft.identity.Identity.syncCard(p, card, com.slop.projectminecraft.identity.Identity.RING);
                p.teleportTo(level, origin.x + 0.5, origin.y, origin.z + 0.5, 0, 0);
                com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.RING);
                com.slop.projectminecraft.identity.RingKit.tourTier(p, 3);
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 120, 2));
                log("ring_id: card synced " + synced + ", worn " + com.slop.projectminecraft.identity.Identity.active(p) + ", in hand " + p.getMainHandItem().getItem()
                        + ", ring kept " + (p.getInventory().countItem(Ring.THE_RING.get()) > 0) + ", name "
                        + com.slop.projectminecraft.identity.Identity.name(com.slop.projectminecraft.identity.Identity.RING, p).getString()
                        + ", wearing " + com.slop.projectminecraft.identity.RingKit.wearing(p) + " | " + com.slop.projectminecraft.identity.RingKit.debug(p));
                idBag = null;
                idSide.clear();
                idPlace(p, 4, 0);
                // from the side, the move's line along +z in the middle of the frame
                camAt(new Vec3(origin.x + 8.0, origin.y + 1.7, origin.z + 2.5), new Vec3(origin.x + 0.5, origin.y + 1.0, origin.z + 2.5));
            });
        }
        if (w == 6) viewFrom(mc, true);
        if (w == 10) grab(mc, shot + "_side_stance");
        for (Object[] m : ID_MOVES) {
            String name = (String) m[0];
            int at = (Integer) m[1], len = (Integer) m[2], kinds = (Integer) m[4];
            double dist = (Double) m[3];
            if (w == at - 4) onServer(server, p -> {
                idPlace(p, dist, kinds);
                if (name.equals("burst")) {
                    idSide.forEach(net.minecraft.world.entity.Entity::discard);
                    idSide.clear();
                    idSide.add(bagAt(p, -4.5, 3.5));
                    idSide.add(bagAt(p, 5.0, 6.0));
                    camAt(new Vec3(origin.x + 13.0, origin.y + 4.2, origin.z + 4.0), new Vec3(origin.x + 0.5, origin.y + 0.8, origin.z + 5.0));
                }
                log("ring_id: " + name + " set up, kinds " + com.slop.projectminecraft.ring.RingEffects.kinds(idBag));
            });
            if (w == at) onServer(server, p -> {
                switch (name) {
                    case "overpaint", "overpaint_back" -> com.slop.projectminecraft.identity.RingKit.swing(p);
                    case "primary" -> com.slop.projectminecraft.identity.RingKit.use(p, false);
                    case "brutal", "burst" -> com.slop.projectminecraft.identity.RingKit.use(p, true);
                    case "trimming", "critique" -> com.slop.projectminecraft.identity.RingKit.guard(p);
                    default -> {}
                }
                log("ring_id: " + name + " -> skill " + com.slop.projectminecraft.identity.RingKit.skill(p));
            });
            // the counters: the golem's blow (a hit from it) a few ticks into the stance
            if ((name.equals("trimming") || name.equals("critique")) && w == at + 6) onServer(server, p -> {
                p.hurt(p.damageSources().mobAttack(idBag), 6);
                log("ring_id: " + name + ": hit in the stance -> skill " + com.slop.projectminecraft.identity.RingKit.skill(p) + " (6 trim / 7 critique)");
            });
            if (w >= at && w < at + len && (w - at) % 2 == 0) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
            if (w == at + len) onServer(server, p -> {
                log("ring_id: " + name + ": " + idLog(p));
                if (name.equals("burst")) for (var g : idSide)
                    log("ring_id: burst: side golem took " + String.format("%.1f", g.getMaxHealth() - g.getHealth()) + " (" + paint(g) + ")");
            });
        }
        // first person: the bear arm held, then Overpainting and Déchaînement Brutal from your own eyes
        int fp = 700;
        if (w == fp) {
            viewFrom(mc, false);
            mc.options.hideGui = false;     // (vanilla draws no hand with the GUI hidden)
            onServer(server, p -> {
                idSide.forEach(net.minecraft.world.entity.Entity::discard);
                idSide.clear();
                idPlace(p, 4, 0);
            });
        }
        if (w == fp + 8) grab(mc, shot + "_fp_held");
        if (w == fp + 12) onServer(server, p -> com.slop.projectminecraft.identity.RingKit.swing(p));
        if (w == fp + 60) onServer(server, p -> idPlace(p, 4, 0));
        if (w == fp + 64) onServer(server, p -> com.slop.projectminecraft.identity.RingKit.use(p, true));
        if (w >= fp + 12 && w < fp + 140 && (w - fp) % 2 == 0) grab(mc, shot + String.format("_fp_f%03d", w - fp - 12));
        // the stance from the front, then the HUD (the GUI back on)
        int fr = 850;
        if (w == fr) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            onServer(server, p -> {
                if (idBag != null) idBag.discard();
                idBag = null;
                p.teleportTo(p.serverLevel(), origin.x + 0.5, origin.y, origin.z + 0.5, 0, 8);
            });
        }
        if (w == fr + 12) grab(mc, shot + "_front");
        if (w == fr + 16) com.slop.projectminecraft.client.identity.RingKitClient.tourMask = true;
        if (w == fr + 24) grab(mc, shot + "_front_masked");
        if (w == fr + 26) {
            com.slop.projectminecraft.client.identity.RingKitClient.tourMask = false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.hideGui = false;
        }
        if (w == fr + 36) grab(mc, shot + "_hud");
        // the Mirror's Ring page: the PDA opened, four worlds on to the Ring
        if (w == fr + 40) onServer(server, p -> com.slop.projectminecraft.identity.Identity.openTerminal(p));
        if (w >= fr + 60 && w <= fr + 66 && mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms && w % 2 == 0) {
            if (w == fr + 60) for (int i = 0; i < com.slop.projectminecraft.identity.Identity.RING; i++) {
                float[] pt = ms.tourPoint("world");
                ms.mouseClicked(pt[0], pt[1], 0);
            }
        }
        if (w == fr + 90) grab(mc, shot + "_mirror_skills");
        if (w == fr + 92 && mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms) {
            float[] pt = ms.tourPoint("tab1");
            ms.mouseClicked(pt[0], pt[1], 0);
        }
        if (w == fr + 110) grab(mc, shot + "_mirror_tab1");
        if (w == fr + 112 && mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms) {
            float[] pt = ms.tourPoint("tab2");
            ms.mouseClicked(pt[0], pt[1], 0);
        }
        if (w == fr + 126) grab(mc, shot + "_mirror_tab2");
        if (w == fr + 128) {
            mc.setScreen(null);
            log("ring_id done");
        }
    }

    private static void look(ServerPlayer p, Vec3 from, Vec3 at) {
        Vec3 d = at.subtract(from);
        float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
        p.teleportTo(p.serverLevel(), from.x, from.y - p.getEyeHeight() + 0.05, from.z, yaw, pitch);     // (+: never a hair inside the floor)
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {});
    }

    private static void finish(Minecraft mc) {
        if (quitting < 0) quitting = 0;
        quitting++;
        if (quitting == 40 && mc.level != null) {
            mc.level.disconnect();
            mc.disconnect();
        }
        if (quitting > 40 && mc.level == null && mc.getSingleplayerServer() == null) mc.stop();
    }

    private static void onServer(MinecraftServer server, Consumer<ServerPlayer> action) {
        server.execute(() -> {
            if (!server.getPlayerList().getPlayers().isEmpty()) action.accept(server.getPlayerList().getPlayers().get(0));
        });
    }

    private RingTour() {}
}
