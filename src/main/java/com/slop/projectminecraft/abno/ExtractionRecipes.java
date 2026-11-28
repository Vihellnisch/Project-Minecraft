package com.slop.projectminecraft.abno;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * What the Extraction machine (gear and weapons) and the Extraction terminal (display figures and eggs: any result whose id
 * ends in {@code _display}) can make, from datapack files at {@code data/<namespace>/extraction/*.json}, so the next
 * abnormality only adds files:
 * <pre>
 * { "abno": "freischutz", "result": "projectminecraft:magic_bullet", "count": 1,
 *   "inputs": [ {"item": "projectminecraft:magic_bullet_shell", "count": 4}, ... ],
 *   "pe": 300, "observation": 4, "beaten": false, "color": "4FA8FF", "order": 1 }
 * </pre>
 * {@code uses} is for a tool abnormality: how many times it must have been used (its count in the works map, under {@code abno}).
 * {@code observation} is the observation level the abnormality needs (works done on it), {@code beaten} that it has been
 * suppressed once, {@code color} the light in the chamber while it forms. Shown sorted by abnormality, then {@code order}.
 */
public final class ExtractionRecipes extends SimpleJsonResourceReloadListener {
    public record Input(Item item, int count) {}

    public record Recipe(ResourceLocation id, String abno, ItemStack result, List<Input> inputs, int pe, int observation, boolean beaten, int color, int order, int uses) {
        /** Made at the Extraction terminal (facing the tank) rather than in the machine: every display figure and egg, and the tools' portable copies. */
        public boolean terminal() {
            String path = BuiltInRegistries.ITEM.getKey(result.getItem()).getPath();
            return path.endsWith("_display") || path.endsWith("_portable");
        }
    }

    /** What the terminal makes (the displays and eggs), in the order shown. */
    public static List<Recipe> terminal() {
        return recipes.stream().filter(Recipe::terminal).toList();
    }

    /** What the machine makes (the E.G.O gear and weapons), in the order shown. */
    public static List<Recipe> machine() {
        return recipes.stream().filter(r -> !r.terminal()).toList();
    }

    private static List<Recipe> recipes = List.of();

    public static List<Recipe> all() {
        return recipes;
    }

    public static Recipe get(ResourceLocation id) {
        for (Recipe r : recipes) if (r.id().equals(id)) return r;
        return null;
    }

    private ExtractionRecipes() {
        super(new Gson(), "extraction");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(new ExtractionRecipes());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Recipe> out = new ArrayList<>();
        files.forEach((id, json) -> {
            try {
                JsonObject o = GsonHelper.convertToJsonObject(json, "extraction");
                Item result = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(o, "result")));
                if (result == Items.AIR) throw new IllegalArgumentException("unknown result");
                List<Input> inputs = new ArrayList<>();
                for (JsonElement el : GsonHelper.getAsJsonArray(o, "inputs", new com.google.gson.JsonArray())) {
                    JsonObject in = el.getAsJsonObject();
                    Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(in, "item")));
                    if (item == Items.AIR) throw new IllegalArgumentException("unknown input " + in);
                    inputs.add(new Input(item, GsonHelper.getAsInt(in, "count", 1)));
                }
                out.add(new Recipe(id, GsonHelper.getAsString(o, "abno", ""), new ItemStack(result, GsonHelper.getAsInt(o, "count", 1)), List.copyOf(inputs),
                        GsonHelper.getAsInt(o, "pe", 0), GsonHelper.getAsInt(o, "observation", 0), GsonHelper.getAsBoolean(o, "beaten", false),
                        Integer.parseInt(GsonHelper.getAsString(o, "color", "7FE8C8"), 16), GsonHelper.getAsInt(o, "order", 0), GsonHelper.getAsInt(o, "uses", 0)));
            } catch (RuntimeException ex) {
                ProjectMinecraft.LOGGER.error("Bad extraction recipe {}: {}", id, ex.getMessage());
            }
        });
        out.sort(Comparator.comparing(Recipe::abno).thenComparingInt(Recipe::order).thenComparing(r -> r.id().toString()));
        recipes = List.copyOf(out);
        ProjectMinecraft.LOGGER.info("Loaded {} extraction recipes", recipes.size());
    }
}
