package com.slop.projectminecraft.siltcurrent;

import com.mojang.serialization.MapCodec;
import com.slop.projectminecraft.ProjectMinecraft;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Siltcurrent Reef: a small island of blue silt and reef stone out at sea, where the Siltcurrent sleeps under the arena in
 * its middle. Laid out by {@link SiltReefPiece}; while you're on it, the client turns the world abyssal (SiltAtmosphere).
 */
public class SiltReef extends Structure {
    public static final MapCodec<SiltReef> CODEC = simpleCodec(SiltReef::new);

    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ProjectMinecraft.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ProjectMinecraft.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<SiltReef>> TYPE = TYPES.register("siltcurrent_reef", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("siltcurrent_reef",
            () -> (StructurePieceType.ContextlessType) SiltReefPiece::new);

    public SiltReef(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        SiltReefPiece piece = SiltReefPiece.create(ctx);
        if (piece == null) return Optional.empty();
        return Optional.of(new GenerationStub(piece.centre(), b -> b.addPiece(piece)));
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }
}
