package com.slop.projectminecraft.client.wildhunt;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Extra model parts written by tools/gen_heathcliff.py as JSON (models/entity/&lt;name&gt;_parts.json): each part sits on a
 * PlayerModel part (head, body, an arm or a leg) or on another extra part, in Java model space (y down, front -z), with box UV
 * on a sheet declared 64x64 (painted at 128). The layer is built from the JSON, so the game and the generator's previews
 * always match. Drawn by following the humanoid model's posed parts.
 */
public final class PartsModel {
    static final List<String> HUMANOID = List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg");

    final Map<String, String> parentOf = new LinkedHashMap<>();
    final Map<String, ModelPart> parts = new HashMap<>();
    final List<String> tops = new ArrayList<>();

    /** The JSON spec, read from the mod's own resources (the layer is baked before resource packs load). */
    static JsonObject spec(String name) {
        String path = "/assets/" + ProjectMinecraft.MODID + "/models/entity/" + name + "_parts.json";
        try (InputStream in = PartsModel.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            throw new RuntimeException("Couldn't read " + path, e);
        }
    }

    static float[] f3(JsonArray a) {
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    /** The layer for a spec: every part a child of the root (or of its parent extra part), named as in the JSON. */
    public static LayerDefinition create(String name) {
        JsonObject spec = spec(name);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, PartDefinition> defs = new HashMap<>();
        for (JsonElement el : spec.getAsJsonArray("parts")) {
            JsonObject p = el.getAsJsonObject();
            CubeListBuilder b = CubeListBuilder.create();
            for (JsonElement be : p.getAsJsonArray("boxes")) {
                JsonObject box = be.getAsJsonObject();
                JsonArray uv = box.getAsJsonArray("uv");
                float[] from = f3(box.getAsJsonArray("from")), size = f3(box.getAsJsonArray("size"));
                float inflate = box.has("inflate") ? box.get("inflate").getAsFloat() : 0;
                b.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(from[0], from[1], from[2], size[0], size[1], size[2], new CubeDeformation(inflate));
            }
            float[] piv = f3(p.getAsJsonArray("pivot")), rot = f3(p.getAsJsonArray("rot"));
            String parent = p.get("parent").getAsString();
            PartDefinition at = HUMANOID.contains(parent) ? root : defs.get(parent);
            if (at == null) throw new IllegalStateException(name + ": part " + p.get("name") + " before its parent " + parent);
            defs.put(p.get("name").getAsString(), at.addOrReplaceChild(p.get("name").getAsString(), b, PartPose.offsetAndRotation(piv[0], piv[1], piv[2], rot[0], rot[1], rot[2])));
        }
        int sheet = spec.has("sheet") ? spec.get("sheet").getAsInt() : 64;     // (units; a busy model's parts may need 128)
        return LayerDefinition.create(mesh, sheet, sheet);
    }

    public PartsModel(String name, ModelPart root) {
        JsonObject spec = spec(name);
        Map<String, ModelPart> byName = new HashMap<>();
        for (JsonElement el : spec.getAsJsonArray("parts")) {
            JsonObject p = el.getAsJsonObject();
            String n = p.get("name").getAsString(), parent = p.get("parent").getAsString();
            ModelPart part = HUMANOID.contains(parent) ? root.getChild(n) : byName.get(parent).getChild(n);
            byName.put(n, part);
            parts.put(n, part);
            parentOf.put(n, parent);
            if (HUMANOID.contains(parent)) tops.add(n);
        }
    }

    public ModelPart part(String name) {
        return parts.get(name);
    }

    /** Every part by name. */
    public Map<String, ModelPart> all() {
        return parts;
    }

    public boolean has(String name) {
        return parts.containsKey(name);
    }

    /** Draws every part on its posed humanoid part (children follow their parents). */
    public void render(HumanoidModel<?> m, PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        render(m, pose, vc, light, overlay, color, (n, parent) -> true);
    }

    /** Draws the top parts {@code which} accepts (by name and humanoid parent), with their children. */
    public void render(HumanoidModel<?> m, PoseStack pose, VertexConsumer vc, int light, int overlay, int color,
                       java.util.function.BiPredicate<String, String> which) {
        for (String n : tops) {
            if (!which.test(n, parentOf.get(n))) continue;
            ModelPart on = switch (parentOf.get(n)) {
                case "head" -> m.head;
                case "body" -> m.body;
                case "right_arm" -> m.rightArm;
                case "left_arm" -> m.leftArm;
                case "right_leg" -> m.rightLeg;
                default -> m.leftLeg;
            };
            pose.pushPose();
            on.translateAndRotate(pose);
            if ((on == m.rightLeg || on == m.leftLeg) && on.hasChild("knee")) {
                // (a leg with a knee: what's on it is on the shin, shoes and all)
                ModelPart k = on.getChild("knee");
                k.translateAndRotate(pose);
                pose.translate(-k.x / 16f, -k.y / 16f, -k.z / 16f);
            }
            parts.get(n).render(pose, vc, light, overlay, color);
            pose.popPose();
        }
    }
}
