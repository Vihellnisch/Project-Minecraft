package com.slop.projectminecraft.thumb;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The respect the Thumb holds you in, kept through death (an attachment): <b>Infractions</b> 0 to 5. Hitting a Soldato who
 * wasn't already after you puts 1 on it, killing one 2; each in-game day with nothing new takes 1 off.
 * <ul>
 * <li>0: the Soldati leave you be; bow to one (crouch, facing him, close) and he tips his hat.</li>
 * <li>1-2: the one you offended and his squad punish you on the spot; the rest stand and watch you.</li>
 * <li>3-4: every Soldato comes for you on sight (the Capo has heard your name).</li>
 * <li>5: Lei Heng comes himself ({@link ThumbSpawns#arrive}), until you've beaten him once; after that only a Tigermark Round calls him,
 * and the Infractions stay at 0, as the Middle's grudge does: his Soldati still turn up, but only fight back.</li>
 * </ul>
 * Your rank (the best Thumb Badge you carry, {@link #rank}): Soldati below it salute you and never start a fight short of 5.
 * Also kept here: {@code debt} (Lei Heng owes you one, phase 5) and {@code beaten}.
 */
public final class Respect {
    private Respect() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProjectMinecraft.MODID);
    public static final Supplier<AttachmentType<CompoundTag>> DATA = ATTACHMENTS.register("thumb",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());

    public static final int MAX = 5, ON_SIGHT = 3;

    static CompoundTag data(Player p) {
        return p.getData(DATA);
    }

    public static int infractions(Player p) {
        return beaten(p) ? 0 : data(p).getInt("infractions");
    }

    public static boolean debt(Player p) {
        return data(p).getBoolean("debt");
    }

    public static boolean beaten(Player p) {
        return data(p).getBoolean("beaten");
    }

    /** How many times they've finished Lei Heng (not spared him). */
    public static int wins(Player p) {
        return data(p).getInt("wins");
    }

    static long day(Level level) {
        return level.getServer() == null ? 0 : level.getServer().overworld().getDayTime() / 24000L;
    }

    static void edit(ServerPlayer p, java.util.function.Consumer<CompoundTag> f) {
        CompoundTag t = data(p).copy();
        f.accept(t);
        p.setData(DATA, t);
        com.slop.projectminecraft.finger.FingerAdvancements.thumb(p);
    }

    static void say(ServerPlayer p, String key, ChatFormatting style) {
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.thumb." + key).withStyle(style));
    }

    /** Puts {@code n} Infractions on you (an insult today), with the warnings for each level and Lei Heng at the top. */
    public static void offend(ServerPlayer p, int n, String why) {
        if (n <= 0 || p.isCreative() || beaten(p)) return;
        int before = infractions(p), to = Math.min(MAX, before + n);
        long today = day(p.level());
        edit(p, t -> {
            t.putInt("infractions", to);
            // (at the top already, more of the same doesn't hold off the days' forgetting: a war you can't win by fighting on)
            if (to > before) t.putLong("offenceDay", today);
            t.putLong("checkedDay", Math.max(t.getLong("checkedDay"), today));
        });
        ProjectMinecraft.LOGGER.debug("Thumb infractions {} -> {} for {} ({})", before, to, p.getName().getString(), why);
        for (int l = before + 1; l <= to; l++) warn(p, l);
        // (like Ricardo: once you've beaten him he never comes by himself; a Tigermark Round calls him)
        if (to >= MAX && !beaten(p) && Config.LEI_HENG_ARRIVES.get()) ThumbSpawns.arrive(p);
    }

    /** Sets the Infractions outright (commands, tours): the warnings for the levels it climbs through, nobody comes yet. */
    public static void set(ServerPlayer p, int n) {
        int to = Math.max(0, Math.min(MAX, n)), before = infractions(p);
        edit(p, t -> {
            t.putInt("infractions", to);
            t.putLong("checkedDay", day(p.level()));
        });
        for (int l = before + 1; l <= to; l++) warn(p, l);
    }

    public static void setDebt(ServerPlayer p, boolean owed) {
        edit(p, t -> t.putBoolean("debt", owed));
    }

    public static void setBeaten(ServerPlayer p, boolean beaten) {
        edit(p, t -> {
            t.putBoolean("beaten", beaten);
            if (beaten) t.putInt("infractions", 0);
        });
    }

    static void warn(ServerPlayer p, int level) {
        say(p, "infractions." + level, level >= ON_SIGHT ? ChatFormatting.RED : ChatFormatting.GOLD);
        p.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 0.7f, level >= ON_SIGHT ? 0.6f : 0.9f);
    }

    // ------------------------------------------------------------------ rank

    static Item[] badges() {
        return new Item[]{ModItems.THUMB_BADGE_1.get(), ModItems.THUMB_BADGE_2.get(), ModItems.THUMB_BADGE_3.get(), ModItems.THUMB_BADGE_CAPO.get()};
    }

    /** Your rank in the Thumb's eyes: the best badge you carry (anywhere in your inventory, or worn in a Curios slot), 0 to 4. */
    public static int rank(Player p) {
        Item[] b = badges();
        for (int r = b.length; r >= 1; r--) {
            Item it = b[r - 1];
            if (p.getInventory().hasAnyMatching(s -> s.is(it))) return r;
            if (p instanceof ServerPlayer sp && com.slop.projectminecraft.identity.Identity.putAway(sp, it)) return r;       // (under an Identity: still theirs)
            if (com.slop.projectminecraft.arsenal.Gloves.CURIOS && com.slop.projectminecraft.compat.CuriosCompat.wearing(p, it)) return r;
        }
        return 0;
    }

    /** The badge for a rank (1 to 3: a Soldato's; 4: the Capo's). */
    public static ItemStack badge(int rank) {
        return new ItemStack(badges()[Math.max(1, Math.min(4, rank)) - 1]);
    }

    /** Thumb weapons' damage for your rank: +4% a rank. */
    public static float rankBonus(Player p) {
        return 1f + 0.04f * rank(p);
    }

    // ------------------------------------------------------------------ insults

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ThumbSoldato s) || s.level().isClientSide || event.getNewDamage() <= 0) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || p.isCreative() || s.support || com.slop.projectminecraft.identity.ThreadRuns.ofRun(s)) return;
        // (a Soldato already fighting you, or one you're already at war with, isn't insulted afresh)
        if (s.getTarget() == p || p.getUUID().equals(s.offended)) return;
        s.offended = p.getUUID();
        offend(p, Config.INFRACTION_HIT.get(), "struck a Soldato");
        s.punish(p);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ThumbSoldato dead) || dead.level().isClientSide) return;
        dead.fallen();
        Entity killer = event.getSource().getEntity();
        if (killer instanceof ServerPlayer p && !p.isCreative() && !dead.support && !com.slop.projectminecraft.identity.ThreadRuns.ofRun(dead))
            offend(p, Config.INFRACTION_KILL.get(), "killed a Soldato");
    }

    // ------------------------------------------------------------------ time

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 7) return;
        CompoundTag t = data(p);
        long today = day(p.level()), checked = t.getLong("checkedDay");
        if (today <= checked) return;
        // a day off for every day since with nothing new
        long quiet = (today - checked) - (t.getLong("offenceDay") >= checked && t.getInt("infractions") > 0 ? 1 : 0);
        int before = t.getInt("infractions"), to = (int) Math.max(0, before - quiet);
        edit(p, e -> {
            e.putLong("checkedDay", today);
            e.putInt("infractions", to);
        });
        if (to < before) say(p, "infractions.down", ChatFormatting.GRAY);
    }
}
