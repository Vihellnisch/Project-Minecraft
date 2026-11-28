package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AbnoBlockEntities {
    private AbnoBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ProjectMinecraft.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkConsoleBlockEntity>> WORK_CONSOLE = TYPES.register("work_console",
            () -> BlockEntityType.Builder.of(WorkConsoleBlockEntity::new, LCorpBlocks.WORK_CONSOLE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EggBlockEntity>> EGG = TYPES.register("abno_egg",
            () -> BlockEntityType.Builder.of(EggBlockEntity::new, LCorpBlocks.FREISCHUTZ_EGG.get(), LCorpBlocks.FREISCHUTZ_EGG_DISPLAY.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExtractorBlockEntity>> EXTRACTOR = TYPES.register("extractor",
            () -> BlockEntityType.Builder.of(ExtractorBlockEntity::new, LCorpBlocks.EXTRACTOR.get()).build(null));
}
