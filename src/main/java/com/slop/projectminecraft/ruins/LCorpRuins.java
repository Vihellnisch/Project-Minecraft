package com.slop.projectminecraft.ruins;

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
 * The ruins of an L Corp branch: a buried Control Team floor (the main room with the Enkephalin tank and the Extraction
 * terminal), a corridor of containment units (one still sealed, the rest broken open: room for more abnormalities), a
 * records room, and the elevator shaft that still reaches the surface. Laid out by {@link LCorpRuinsPiece}.
 */
public class LCorpRuins extends Structure {
    public static final MapCodec<LCorpRuins> CODEC = simpleCodec(LCorpRuins::new);

    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ProjectMinecraft.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ProjectMinecraft.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<LCorpRuins>> TYPE = TYPES.register("lcorp_ruins", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("lcorp_ruins",
            () -> (StructurePieceType.ContextlessType) LCorpRuinsPiece::new);

    public LCorpRuins(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        LCorpRuinsPiece piece = LCorpRuinsPiece.create(ctx);
        return Optional.of(new GenerationStub(piece.origin(), b -> b.addPiece(piece)));
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }
}
