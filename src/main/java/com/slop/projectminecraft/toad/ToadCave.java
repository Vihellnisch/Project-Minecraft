package com.slop.projectminecraft.toad;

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
 * The Blubbering Toad's cave: a dark dome deep under the land, hung with gloom resin, where the toad sits crying; a winding
 * tunnel climbs from it to a resin-rimmed hole in the ground. Laid out by {@link ToadCavePiece}; while you're inside, the client
 * fills it with blue gloom (ToadAtmosphere).
 */
public class ToadCave extends Structure {
    public static final MapCodec<ToadCave> CODEC = simpleCodec(ToadCave::new);

    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ProjectMinecraft.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ProjectMinecraft.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<ToadCave>> TYPE = TYPES.register("toad_cave", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("toad_cave",
            () -> (StructurePieceType.ContextlessType) ToadCavePiece::new);

    public ToadCave(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ToadCavePiece piece = ToadCavePiece.create(ctx);
        if (piece == null) return Optional.empty();
        return Optional.of(new GenerationStub(piece.centre(), b -> b.addPiece(piece)));
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }
}
