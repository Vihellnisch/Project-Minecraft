package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.AbnoItems;
import com.slop.projectminecraft.abno.MagicBulletRifle;
import com.slop.projectminecraft.network.ArsenalActionPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

import static com.slop.projectminecraft.client.abno.FreischutzRenderer.*;

/**
 * His gear on the client: the Darkflame Pipe on whoever wears it (a pale stem, the bowl glowing blue, blue smoke curling up;
 * it's worn in a gift slot, see FellGearClient), the rifle's bullet count under the crosshair, and the rifle itself
 * drawn in the hand (the same long rifle he holds).
 */
public final class AbnoGearClient {
    private AbnoGearClient() {}

    public static final Set<Integer> PIPES = new HashSet<>();
    public static final ModelLayerLocation PIPE_LAYER = new ModelLayerLocation(ProjectMinecraft.id("darkflame_pipe"), "main"),
            RIFLE_LAYER = new ModelLayerLocation(ProjectMinecraft.id("magic_bullet_rifle"), "main");
    static final int SLOT_X = 77, SLOT_Y = 16;

    // ------------------------------------------------------------------ the pipe on the face

    /** The pipe on the face: its own detailed model, see GearModels. */
    public static LayerDefinition createPipe() {
        return GearModels.createPipe();
    }

    public static final class PipeLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        final ModelPart pipe;

        public PipeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, ModelPart pipe) {
            super(parent);
            this.pipe = pipe;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (!PIPES.contains(p.getId()) || p.isInvisible()) return;
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            pose.scale(GearModels.PIPE_SCALE, GearModels.PIPE_SCALE, GearModels.PIPE_SCALE);
            pipe.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GearModels.PIPE)), light, OverlayTexture.NO_OVERLAY);
            pipe.render(pose, buffers.getBuffer(RenderType.eyes(GearModels.PIPE_GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    static final DustParticleOptions SMOKE = new DustParticleOptions(new Vector3f(0.32f, 0.5f, 1.0f), 0.55f);

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            if (mc.level == null) PIPES.clear();
            return;
        }
        if (mc.level.getGameTime() % 3 != 0) return;
        for (Player p : mc.level.players()) {
            if (!PIPES.contains(p.getId()) || p.isInvisible()) continue;
            if (p == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON) continue;
            // the bowl: before the face, a little to the side and below the eyes
            float yaw = p.getYHeadRot() * Mth.DEG_TO_RAD, pitch = p.getXRot() * Mth.DEG_TO_RAD;
            Vec3 fwd = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
            Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
            Vec3 at = p.getEyePosition().add(fwd.scale(0.55)).add(side.scale(0.08)).add(0, -0.08, 0);
            mc.level.addParticle(SMOKE, at.x, at.y, at.z, 0, 0.03, 0);
        }
    }

    /** In his suit, the suit is the skin: the skin's outer layer (jacket, sleeves, trousers) is hidden under it. The renderer sets them again every frame. */
    @SubscribeEvent
    public static void onRenderPlayer(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) {
        var chest = e.getEntity().getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        PlayerModel<AbstractClientPlayer> m = e.getRenderer().getModel();
        com.slop.projectminecraft.client.abno.SmileClient.swing = e.getEntity().getAttackAnim(e.getPartialTick());
        if (chest.is(com.slop.projectminecraft.abno.mountain.MountainItems.COAT.get())) {
            m.jacket.visible = false;
            m.leftSleeve.visible = false;
            m.rightSleeve.visible = false;
        }
        if (e.getEntity().getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS).is(com.slop.projectminecraft.abno.mountain.MountainItems.TROUSERS.get())) {
            m.leftPants.visible = false;
            m.rightPants.visible = false;
        }
        if (chest.is(com.slop.projectminecraft.abno.scorched.ScorchedItems.COAT.get())) {
            // Fourth Match Flame's suit is worn on the skin too (its jacket over it)
            m.jacket.visible = false;
            m.leftSleeve.visible = false;
            m.rightSleeve.visible = false;
        }
        if (e.getEntity().getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS).is(com.slop.projectminecraft.abno.scorched.ScorchedItems.TROUSERS.get())) {
            m.leftPants.visible = false;
            m.rightPants.visible = false;
        }
        if (!chest.is(AbnoItems.MAGIC_BULLET_SUIT.get())) return;
        m.jacket.visible = false;
        m.leftSleeve.visible = false;
        m.rightSleeve.visible = false;
        m.leftPants.visible = false;
        m.rightPants.visible = false;
    }

    // ------------------------------------------------------------------ the rifle

    /** The bullets of this round, just above the hotbar: seven pips, the fired ones lit, the seventh red. */
    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || SnipeView.active()) return;
        ItemStack held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof MagicBulletRifle)) return;
        int n = MagicBulletRifle.count(held);
        GuiGraphics g = e.getGuiGraphics();
        int cx = g.guiWidth() / 2, y = g.guiHeight() - 62;
        for (int i = 0; i < 7; i++) {
            int x = cx - 24 + i * 7;
            boolean fired = i < n, seventh = i == 6;
            g.fill(x, y, x + 5, y + 5, 0xC0000000);
            g.fill(x + 1, y + 1, x + 4, y + 4, fired ? 0xFF6E9CFF : seventh ? (n == 6 ? 0xFFFF4060 : 0xFF6A2030) : 0xFF2A3050);
        }
        // the charge: a bar under the pips while the rifle is raised; full, the next bullet is ready
        if (mc.player.isUsingItem() && mc.player.getUseItem().getItem() instanceof MagicBulletRifle) {
            float c = MagicBulletRifle.charge(mc.player, e.getPartialTick().getGameTimeDeltaPartialTick(false));
            int bx = cx - 24, by = y + 8, bw = 47;
            g.fill(bx, by, bx + bw, by + 3, 0xC0000000);
            boolean full = c >= 1;
            int col = full ? ((mc.player.tickCount / 3) % 2 == 0 ? 0xFFBFE0FF : 0xFF6E9CFF) : 0xFF3A5BC0;
            g.fill(bx + 1, by + 1, bx + 1 + (int) ((bw - 2) * c), by + 2, col);
            if (full) {
                String label = n == 6 ? "THE SEVENTH" : "BULLET " + (n + 1);
                g.drawString(mc.font, label, cx + 28, y - 1, n == 6 ? 0xFFFF6070 : 0xFFBFE0FF, true);
            }
        }
        // resonance (suit, pipe and rifle together): a thin blue line over the pips
        if (MagicBulletRifle.resonating(mc.player)) {
            int a = 140 + (int) (80 * Math.sin(mc.player.tickCount * 0.15));
            g.fill(cx - 24, y - 3, cx + 23, y - 2, (a << 24) | 0x6E9CFF);
        }
    }

    public static LayerDefinition createRifle() {
        return GearModels.createRifle();
    }

    /** The rifle in the hand (and on the ground, in frames): his long rifle, the grip at the item's centre, the barrel forward. */
    public static final class RifleItem extends BlockEntityWithoutLevelRenderer {
        private ModelPart rifle;

        public RifleItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (rifle == null) rifle = Minecraft.getInstance().getEntityModels().bakeLayer(RIFLE_LAYER);
            if (stack == RifleAnim.SKIP && (ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) return;
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(GearModels.RIFLE_SCALE, GearModels.RIFLE_SCALE, GearModels.RIFLE_SCALE);
            rifle.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GearModels.RIFLE)), light, overlay);
            pose.popPose();
        }
    }
}
