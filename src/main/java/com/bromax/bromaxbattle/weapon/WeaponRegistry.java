package com.bromax.bromaxbattle.weapon;

import com.bromax.bromaxbattle.BromaxBattle;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;
import net.minecraft.core.registries.BuiltInRegistries;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class WeaponRegistry {
    public static final WeaponRegistry INSTANCE = new WeaponRegistry();

    private final Map<String, WeaponAttributes>          itemOverrides       = new HashMap<>();
    private final Map<WeaponCategory, WeaponAttributes>  categoryDefaults    = new EnumMap<>(WeaponCategory.class);
    private final Map<String, WeaponAttributes>          classificationCache = new ConcurrentHashMap<>();

    public void init() {
        loadBuiltinDefaults();
        loadExternalOverrides();
        CategoryAssignments.load();
    }

    private void loadBuiltinDefaults() {
        for (WeaponCategory cat : WeaponCategory.values()) {
            String path = "assets/bromax_battle/weapon_attributes/" + cat.name().toLowerCase() + ".json";
            try (InputStream is = WeaponRegistry.class.getClassLoader().getResourceAsStream(path)) {
                if (is == null) continue;
                JsonObject json = JsonParser.parseReader(new InputStreamReader(is)).getAsJsonObject();
                categoryDefaults.put(cat, parseAttributes(json));
            } catch (Exception e) {
                BromaxBattle.LOGGER.error("Failed to load weapon defaults for {}: {}", cat, e.getMessage());
            }
        }
    }

    private void loadExternalOverrides() {
        File overrideDir = FMLPaths.CONFIGDIR.get().resolve("bromax_battle/weapon_attributes").toFile();
        if (!overrideDir.exists()) { overrideDir.mkdirs(); return; }
        File[] files = overrideDir.listFiles((d, name) -> name.endsWith(".json"));
        if (files == null) return;
        for (File file : files) {
            try (FileReader reader = new FileReader(file)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (!json.has("item")) continue;
                String itemId = json.get("item").getAsString();
                itemOverrides.put(itemId, parseAttributes(json));
                BromaxBattle.LOGGER.info("Loaded weapon override for '{}'", itemId);
            } catch (Exception e) {
                BromaxBattle.LOGGER.error("Failed to load weapon override '{}': {}", file.getName(), e.getMessage());
            }
        }
    }

    public Set<ResourceLocation> getAllAnimationIds() {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        for (WeaponAttributes attrs : categoryDefaults.values()) {
            for (AttackDefinition a : attrs.attacks) { if (a.animation != null) ids.add(a.animation); }
            if (attrs.idleAnimation != null) ids.add(attrs.idleAnimation);
            if (attrs.charge != null && attrs.charge.animation != null) ids.add(attrs.charge.animation);
        }
        for (WeaponAttributes attrs : itemOverrides.values()) {
            for (AttackDefinition a : attrs.attacks) { if (a.animation != null) ids.add(a.animation); }
            if (attrs.idleAnimation != null) ids.add(attrs.idleAnimation);
            if (attrs.charge != null && attrs.charge.animation != null) ids.add(attrs.charge.animation);
        }
        return Collections.unmodifiableSet(ids);
    }

    public WeaponAttributes getAttributes(ItemStack stack) {
        // null means "not a BHB weapon": bare hands, blocks, tools and the like fight as in vanilla
        if (stack.isEmpty()) return null;

        ResourceLocation regName = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String itemKey = regName != null ? regName.toString() : null;

        if (itemKey != null) {
            WeaponAttributes override = itemOverrides.get(itemKey);
            if (override != null) return override;
            WeaponAttributes cached = classificationCache.get(itemKey);
            if (cached != null) return cached;

            // Config category assignment beats the classifier
            WeaponCategory assigned = CategoryAssignments.lookup(itemKey);
            if (assigned != null) {
                WeaponAttributes attrs = categoryDefaults.get(assigned);
                if (attrs != null) {
                    classificationCache.put(itemKey, attrs);
                    return attrs;
                }
            }
        }

        ClassificationResult result = WeaponClassifier.classify(stack);
        WeaponAttributes attrs = null;
        if (result.confidence > 0) attrs = categoryDefaults.get(result.category);

        if (itemKey != null && attrs != null) classificationCache.put(itemKey, attrs);
        return attrs;
    }

    private WeaponAttributes parseAttributes(JsonObject json) {
        if (!json.has("category")) throw new IllegalArgumentException("Missing 'category' field");
        WeaponCategory cat;
        try {
            cat = WeaponCategory.valueOf(json.get("category").getAsString().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown category: " + json.get("category").getAsString());
        }

        ResourceLocation idleAnimation = null;
        if (json.has("idle")) {
            idleAnimation = ResourceLocation.parse(json.get("idle").getAsString());
        }

        List<AttackDefinition> attacks = new ArrayList<>();
        if (!json.has("attacks")) return new WeaponAttributes(cat, attacks, idleAnimation);

        for (JsonElement elem : json.getAsJsonArray("attacks")) {
            try {
                JsonObject a = elem.getAsJsonObject();
                if (!a.has("animation")) continue;
                ResourceLocation animation    = ResourceLocation.parse(a.get("animation").getAsString());
                int   weight          = a.has("weight")            ? a.get("weight").getAsInt()            : 100;
                float speedMultiplier = a.has("speed_multiplier")  ? a.get("speed_multiplier").getAsFloat() : 1.0f;
                float damageMultiplier= a.has("damage_multiplier") ? a.get("damage_multiplier").getAsFloat(): 1.0f;
                int   hitDelay        = a.has("hit_delay")         ? Math.min(a.get("hit_delay").getAsInt(), 15) : 0;
                AttackDefinition def = new AttackDefinition(animation, weight, speedMultiplier, damageMultiplier, hitDelay);
                if (a.has("impact")) def.impact = Math.max(0f, Math.min(1f, a.get("impact").getAsFloat()));
                attacks.add(def);
            } catch (Exception e) {
                BromaxBattle.LOGGER.warn("Skipping malformed attack entry in {}: {}", cat, e.getMessage());
            }
        }

        WeaponAttributes attrs = new WeaponAttributes(cat, attacks, idleAnimation);
        if (json.has("charge")) {
            try {
                JsonObject c = json.getAsJsonObject("charge");
                AttackDefinition def = new AttackDefinition(ResourceLocation.parse(c.get("animation").getAsString()), 1,
                        c.has("speed_multiplier") ? c.get("speed_multiplier").getAsFloat() : 0.7f, 1.0f,
                        c.has("hit_delay") ? Math.min(c.get("hit_delay").getAsInt(), 15) : 0);
                if (c.has("impact")) def.impact = Math.max(0f, Math.min(1f, c.get("impact").getAsFloat()));
                attrs.charge = def;
            } catch (Exception e) {
                BromaxBattle.LOGGER.warn("Skipping malformed charge entry in {}: {}", cat, e.getMessage());
            }
        }
        return attrs;
    }
}
