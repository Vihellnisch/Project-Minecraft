package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.index.Blindfold;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** The blindfold on a player's face, and the white cloak that comes with doing as you're told. */
public class BlindfoldLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    static final int CLOAKS = 3;
    /** How long a cloak they've earned: 0 (none) to 3. */
    public static ToIntFunction<AbstractClientPlayer> cloak = p -> 0;

    final PartsModel band;
    final PartsModel[] cloaks = new PartsModel[CLOAKS];
    final List<List<ModelPart>> tops = new ArrayList<>();

    public BlindfoldLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models) {
        super(parent);
        band = new PartsModel("blindfold", models.bakeLayer(FigureRenderer.layer("blindfold")));
        for (int i = 0; i < CLOAKS; i++) {
            cloaks[i] = new PartsModel("index_cloak_" + (i + 1), models.bakeLayer(FigureRenderer.layer("index_cloak_" + (i + 1))));
            tops.add(cloaks[i].all().entrySet().stream().filter(e -> e.getKey().startsWith("cape_") && e.getKey().endsWith("_1")).map(Map.Entry::getValue).toList());
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age,
                       float headYaw, float headPitch) {
        if (p.isInvisible() || !Blindfold.worn(p)) return;
        band.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(FigureRenderer.tex("blindfold_parts"))), light, OverlayTexture.NO_OVERLAY, -1);
        int c = Math.min(CLOAKS, cloak.applyAsInt(p));
        if (c <= 0 || com.slop.projectminecraft.client.identity.IndexKitClient.wearing(p)) return;     // (the Messenger has a cloak of their own)
        PartsModel m = cloaks[c - 1];
        float go = Math.min(1, limbAmount * 1.2f);
        m.all().forEach((n, part) -> {
            if (!n.startsWith("cape_")) return;
            part.resetPose();
            part.xRot += 0.012f * Mth.sin(age * 0.08f + part.x + (n.endsWith("_1") ? 0 : 1.2f));
        });
        FigureRenderer.trail(tops.get(c - 1), go * (0.62f + 0.05f * Mth.sin(age * 0.35f)));
        m.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(FigureRenderer.tex("index_cloak_" + c + "_parts"))), light, OverlayTexture.NO_OVERLAY, -1);
    }
}
