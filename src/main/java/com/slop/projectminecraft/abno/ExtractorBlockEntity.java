package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.ExtractorStatePayload;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The Extraction machine at work:
 * <ol>
 * <li>IDLE: the hatch's screen lists what it can make (ExtractionRecipes); Load takes that recipe's materials from you
 * into the machine.</li>
 * <li>LOADED: hold use on the pump's lever: each stroke draws PE out of the world's tanks (every tank in the world drops
 * with it) into the machine until the recipe's PE is in. What's pumped stays pumped; Cancel gives back the materials and
 * the PE.</li>
 * <li>RUNNING for {@link Config#EXTRACTION_SECONDS}: the chamber fills with light and the E.G.O forms inside the glass.
 * It runs by the clock, so walking away (even unloading it) doesn't stop it.</li>
 * <li>DONE: the glass opens with a hiss; use any part of it to take the E.G.O out.</li>
 * </ol>
 */
public class ExtractorBlockEntity extends BlockEntity {
    public static final byte IDLE = 0, LOADED = 1, RUNNING = 2, DONE = 3;

    byte state = IDLE;
    ResourceLocation recipe;
    ItemStack result = ItemStack.EMPTY;
    int color = 0x7FE8C8, need, pumped;
    long runStart, runEnd, lastPump = -1000, stateAt;
    /** The materials loaded, given back on Cancel. */
    final List<ItemStack> held = new ArrayList<>();

    public ExtractorBlockEntity(BlockPos pos, BlockState s) {
        super(AbnoBlockEntities.EXTRACTOR.get(), pos, s);
    }

    // ------------------------------------------------------------------ what the renderer reads

    public byte state() {
        return state;
    }

    public ItemStack result() {
        return result;
    }

    public int color() {
        return color;
    }

    public float pumpedFraction() {
        return need <= 0 ? 0 : Math.min(1, pumped / (float) need);
    }

    public long runStart() {
        return runStart;
    }

    public long runEnd() {
        return runEnd;
    }

    public long lastPump() {
        return lastPump;
    }

    public long stateAt() {
        return stateAt;
    }

    public Direction facing() {
        return getBlockState().getValue(Extractor.Core.FACING);
    }

    // ------------------------------------------------------------------ using it

    /** A click on part (dx, dy, dz): the pump pumps; with the E.G.O ready anything takes it out; otherwise the hatch opens. */
    public void use(ServerPlayer p, int dx, int dy, int dz) {
        if (dx == Extractor.PUMP_DX) pump(p);
        else if (state == DONE) take(p);
        else sendState(p, true);
    }

    static void say(ServerPlayer p, String s, ChatFormatting c) {
        p.displayClientMessage(Component.literal(s).withStyle(c), true);
    }

    void sound(SoundEvent e, float vol, float pitch) {
        if (level != null) level.playSound(null, worldPosition.above(), e, SoundSource.BLOCKS, vol, pitch);
    }

    /** Why this recipe can't be loaded by {@code p} now (null: it can). */
    static String lock(ServerPlayer p, ExtractionRecipes.Recipe r) {
        Enkephalin e = Enkephalin.get(p.server);
        if (!r.abno().isEmpty() && e.observation(r.abno()) < r.observation())
            return "Needs observation Lv " + r.observation() + " (now " + e.observation(r.abno()) + ")";
        if (r.beaten() && !e.beaten(r.abno())) return "Needs it suppressed once";
        if (r.uses() > 0 && e.works(r.abno()) < r.uses())
            return "Needs it used " + r.uses() + (r.uses() == 1 ? " time" : " times") + " (now " + e.works(r.abno()) + ")";
        for (ExtractionRecipes.Input in : r.inputs())
            if (Extraction.count(p, in.item()) < in.count()) return "Needs " + in.count() + " " + new ItemStack(in.item()).getHoverName().getString();
        return null;
    }

    /** Load: the recipe's materials go into the machine. */
    public void load(ServerPlayer p, ResourceLocation id) {
        var asked = ExtractionRecipes.get(id);
        if (asked != null && asked.terminal()) return; // displays and eggs are made at the terminal
        if (!near(p)) return;
        ExtractionRecipes.Recipe r = ExtractionRecipes.get(id);
        if (r == null) return;
        if (state != IDLE) {
            say(p, "The machine is already loaded.", ChatFormatting.RED);
        } else {
            String why = lock(p, r);
            if (why != null) {
                say(p, why + ".", ChatFormatting.RED);
                sound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f);
            } else {
                held.clear();
                for (ExtractionRecipes.Input in : r.inputs()) {
                    Extraction.take(p, in.item(), in.count());
                    held.add(new ItemStack(in.item(), in.count()));
                }
                recipe = r.id();
                result = r.result().copy();
                color = r.color();
                need = r.pe();
                pumped = 0;
                setState(LOADED);
                sound(ModSounds.EXTRACT_HATCH.get(), 0.9f, 1.0f);
                say(p, "Loaded. Hold the pump's lever to draw " + need + " PE from the tanks.", ChatFormatting.GOLD);
                if (need <= 0) run();
            }
        }
        sendState(p, false);
    }

    /** Cancel (before it runs): the materials back to you, the PE back into the tanks. */
    public void cancel(ServerPlayer p) {
        if (!near(p) || state != LOADED) return;
        for (ItemStack s : held) {
            ItemStack back = s.copy();
            if (!p.getInventory().add(back)) p.drop(back, false);
        }
        Enkephalin.get(p.server).add(p.server, pumped);
        held.clear();
        clear();
        sound(ModSounds.EXTRACT_HATCH.get(), 0.9f, 0.8f);
        sendState(p, false);
    }

    boolean near(ServerPlayer p) {
        return p.distanceToSqr(worldPosition.getCenter()) < 100 && level != null && level.getBlockEntity(worldPosition) == this;
    }

    /** One stroke of the pump (held use repeats it every 4 ticks: about 3 s to fill a recipe). */
    void pump(ServerPlayer p) {
        if (!(level instanceof ServerLevel sl)) return;
        if (state != LOADED) {
            say(p, state == IDLE ? "Load the hatch first." : state == RUNNING ? "It's already running." : "Take out what it made first.", ChatFormatting.GRAY);
            return;
        }
        Enkephalin e = Enkephalin.get(sl);
        int step = Math.max(2, (need + 14) / 15);
        int move = Math.min(step, Math.min(need - pumped, e.amount()));
        if (move <= 0) {
            say(p, "The tanks are empty: " + pumped + " / " + need + " PE pumped.", ChatFormatting.RED);
            sound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f);
            return;
        }
        e.add(sl.getServer(), -move);
        pumped += move;
        lastPump = sl.getGameTime();
        sound(ModSounds.EXTRACT_PUMP.get(), 0.7f, 0.85f + 0.4f * pumpedFraction());
        say(p, "Pumping Enkephalin  " + pumped + " / " + need + " PE", ChatFormatting.AQUA);
        if (pumped >= need) run();
        else sync();
    }

    void run() {
        if (level == null) return;
        runStart = level.getGameTime();
        runEnd = runStart + Config.EXTRACTION_SECONDS.get() * 20L;
        setState(RUNNING);
        sound(ModSounds.EXTRACT_HUM.get(), 1.0f, 1.0f);
    }

    void take(ServerPlayer p) {
        ItemStack out = result.copy();
        if (!p.getInventory().add(out)) p.drop(out, false);
        say(p, "Extracted: " + result.getHoverName().getString(), ChatFormatting.GOLD);
        sound(SoundEvents.ITEM_PICKUP, 0.8f, 0.8f);
        clear();
    }

    void clear() {
        recipe = null;
        result = ItemStack.EMPTY;
        need = pumped = 0;
        held.clear();
        setState(IDLE);
    }

    void setState(byte s) {
        state = s;
        stateAt = level == null ? 0 : level.getGameTime();
        sync();
    }

    void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void serverTick() {
        if (!(level instanceof ServerLevel sl) || state != RUNNING) return;
        long now = sl.getGameTime();
        if (now < runEnd) {
            if ((now - runStart) % 40 == 39) sound(ModSounds.EXTRACT_HUM.get(), 0.9f, 1.0f + 0.25f * (now - runStart) / Math.max(1f, runEnd - runStart));
            return;
        }
        setState(DONE);
        sound(ModSounds.EXTRACT_HISS.get(), 1.0f, 1.0f);
        Direction f = facing();
        // steam escaping low at the doors' edges
        for (int side = -1; side <= 1; side += 2) {
            Direction r = Extractor.right(f);
            Vec3 at = Vec3.atBottomCenterOf(worldPosition).add(f.getStepX() * 1.25 + r.getStepX() * side * 0.55, 1.3, f.getStepZ() * 1.25 + r.getStepZ() * side * 0.55);
            sl.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 4, 0.05, 0.4, 0.05, 0.01);
        }
    }

    // ------------------------------------------------------------------ the hatch's screen

    public void sendState(ServerPlayer p, boolean open) {
        List<ExtractorStatePayload.Row> rows = new ArrayList<>();
        for (ExtractionRecipes.Recipe r : ExtractionRecipes.machine()) {
            List<ItemStack> inputs = new ArrayList<>();
            List<Integer> have = new ArrayList<>();
            for (ExtractionRecipes.Input in : r.inputs()) {
                inputs.add(new ItemStack(in.item(), in.count()));
                have.add(Extraction.count(p, in.item()));
            }
            String why = lock(p, r);
            rows.add(new ExtractorStatePayload.Row(r.id(), r.result().copy(), inputs, have, r.pe(), why == null ? "" : why, r.abno()));
        }
        PacketDistributor.sendToPlayer(p, new ExtractorStatePayload(worldPosition, open, state, recipe == null ? "" : recipe.toString(), pumped, need,
                Enkephalin.get(p.server).amount(), rows));
    }

    // ------------------------------------------------------------------ saving and syncing

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putByte("State", state);
        if (recipe != null) tag.putString("Recipe", recipe.toString());
        if (!result.isEmpty()) tag.put("Result", result.save(reg));
        tag.putInt("Color", color);
        tag.putInt("Need", need);
        tag.putInt("Pumped", pumped);
        tag.putLong("RunStart", runStart);
        tag.putLong("RunEnd", runEnd);
        tag.putLong("LastPump", lastPump);
        tag.putLong("StateAt", stateAt);
        ListTag h = new ListTag();
        for (ItemStack s : held) if (!s.isEmpty()) h.add(s.save(reg));
        tag.put("Held", h);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        state = tag.getByte("State");
        recipe = tag.contains("Recipe") ? ResourceLocation.tryParse(tag.getString("Recipe")) : null;
        result = tag.contains("Result") ? ItemStack.parseOptional(reg, tag.getCompound("Result")) : ItemStack.EMPTY;
        color = tag.contains("Color") ? tag.getInt("Color") : 0x7FE8C8;
        need = tag.getInt("Need");
        pumped = tag.getInt("Pumped");
        runStart = tag.getLong("RunStart");
        runEnd = tag.getLong("RunEnd");
        lastPump = tag.contains("LastPump") ? tag.getLong("LastPump") : -1000;
        stateAt = tag.getLong("StateAt");
        held.clear();
        for (Tag t : tag.getList("Held", Tag.TAG_COMPOUND)) held.add(ItemStack.parseOptional(reg, (CompoundTag) t));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        return saveWithoutMetadata(reg);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
