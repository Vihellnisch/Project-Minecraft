package com.slop.projectminecraft.warzone;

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
 * The Smoke War Front: a stretch of the old war's trench-cut plain where Der Fluchschütze waits at the centre. Laid out by
 * {@link SmokeWarPiece}; while you're inside, the client turns the sky to the war's (WarzoneClient).
 */
public class SmokeWarFront extends Structure {
    public static final MapCodec<SmokeWarFront> CODEC = simpleCodec(SmokeWarFront::new);

    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ProjectMinecraft.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ProjectMinecraft.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<SmokeWarFront>> TYPE = TYPES.register("smoke_war_front", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("smoke_war_front",
            () -> (StructurePieceType.ContextlessType) SmokeWarPiece::new);

    public SmokeWarFront(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        SmokeWarPiece piece = SmokeWarPiece.create(ctx);
        if (piece == null) return Optional.empty();
        return Optional.of(new GenerationStub(piece.centre(), b -> b.addPiece(piece)));
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }
}
