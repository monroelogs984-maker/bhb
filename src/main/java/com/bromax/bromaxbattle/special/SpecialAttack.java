package com.bromax.bromaxbattle.special;

import com.bromax.bromaxbattle.BromaxBattle;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.ResourceLocation;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A special attack, read from {@code assets/<namespace>/specials/<path>.json} or registered in code
 * ({@link #register}) by another mod. Hits and server steps run on the server, client steps
 * (shake, flame trails, block upheaval) on every client that sees the user.
 */
public final class SpecialAttack {

    /** Where a hit looks for enemies. */
    public enum Shape { TARGET, FRONT, AROUND, LINE }

    /** A potion effect a hit puts on what it lands on. */
    public static final class Effect {
        private final ResourceLocation id;
        private final int ticks, amplifier;
        public Effect(ResourceLocation id, int ticks, int amplifier) { this.id = id; this.ticks = ticks; this.amplifier = amplifier; }
        public ResourceLocation id() { return id; }
        public int ticks() { return ticks; }
        public int amplifier() { return amplifier; }
    }

    /**
     * One hit. {@code pull} draws targets toward the user, {@code pierce} ignores armour, {@code unblockable}
     * goes around shields, {@code shieldbreak} disables a blocking player's shield, {@code dismount} knocks
     * riders off, {@code wounded} multiplies damage on targets below half health.
     */
    public static final class Hit {
        private final int tick, fireTicks;
        private final float share, range, knockback, launch, pull, wounded;
        private final Shape shape;
        private final boolean pierce, unblockable, shieldbreak, dismount;
        private final List<Effect> effects;

        public Hit(int tick, float share, Shape shape, float range, float knockback, float launch, int fireTicks,
                   float pull, boolean pierce, float wounded, List<Effect> effects,
                   boolean unblockable, boolean shieldbreak, boolean dismount) {
            this.tick = tick; this.share = share; this.shape = shape; this.range = range; this.knockback = knockback;
            this.launch = launch; this.fireTicks = fireTicks; this.pull = pull; this.pierce = pierce; this.wounded = wounded;
            this.effects = effects; this.unblockable = unblockable; this.shieldbreak = shieldbreak; this.dismount = dismount;
        }
        public int tick() { return tick; }
        public float share() { return share; }
        public Shape shape() { return shape; }
        public float range() { return range; }
        public float knockback() { return knockback; }
        public float launch() { return launch; }
        public int fireTicks() { return fireTicks; }
        public float pull() { return pull; }
        public boolean pierce() { return pierce; }
        public float wounded() { return wounded; }
        public List<Effect> effects() { return effects; }
        public boolean unblockable() { return unblockable; }
        public boolean shieldbreak() { return shieldbreak; }
        public boolean dismount() { return dismount; }
    }

    /**
     * One timed effect: {@code type} is sound, particles, ring, line, move, behind, deflect, lightning (server)
     * or shake, flames, upheaval, ghost (client).
     */
    public static final class Step {
        private static final Set<String> SERVER_STEPS = new HashSet<>(Arrays.asList(
                "sound", "particles", "ring", "line", "move", "behind", "deflect", "lightning"));
        private final int tick;
        private final String type;
        private final JsonObject args;
        public Step(int tick, String type, JsonObject args) { this.tick = tick; this.type = type; this.args = args; }
        public int tick() { return tick; }
        public String type() { return type; }
        public JsonObject args() { return args; }
        public float f(String k, float d) { return args.has(k) ? args.get(k).getAsFloat() : d; }
        public int i(String k, int d) { return args.has(k) ? args.get(k).getAsInt() : d; }
        public String s(String k, String d) { return args.has(k) ? args.get(k).getAsString() : d; }
        public boolean server() { return SERVER_STEPS.contains(type); }
    }

    public final ResourceLocation id;
    public final ResourceLocation animation;
    /** Ticks from unleashing to the end of the special, the same for every weapon. */
    public final int duration;
    public final List<Hit> hits;
    public final List<Step> steps;

    public SpecialAttack(ResourceLocation id, ResourceLocation animation, int duration, List<Hit> hits, List<Step> steps) {
        this.id = id;
        this.animation = animation;
        this.duration = duration;
        this.hits = Collections.unmodifiableList(hits);
        this.steps = Collections.unmodifiableList(steps);
    }

    public String nameKey() {
        return "special." + id.getResourceDomain() + "." + id.getResourcePath();
    }

    // ── registry ─────────────────────────────────────────────────────────────

    private static final Map<ResourceLocation, SpecialAttack> REGISTRY = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> MISSING = ConcurrentHashMap.newKeySet();

    /** For other mods: add or replace a special. */
    public static void register(SpecialAttack special) {
        REGISTRY.put(special.id, special);
        MISSING.remove(special.id);
    }

    public static SpecialAttack get(ResourceLocation id) {
        SpecialAttack s = REGISTRY.get(id);
        if (s != null || MISSING.contains(id)) return s;
        String path = "assets/" + id.getResourceDomain() + "/specials/" + id.getResourcePath() + ".json";
        try (InputStream in = SpecialAttack.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                MISSING.add(id);
                return null;
            }
            s = parse(id, new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            REGISTRY.put(id, s);
            return s;
        } catch (Exception e) {
            BromaxBattle.LOGGER.error("Bad special attack {}: {}", id, e.toString());
            MISSING.add(id);
            return null;
        }
    }

    private static boolean flag(JsonObject h, String k) {
        return h.has(k) && h.get(k).getAsBoolean();
    }

    private static List<Effect> effects(JsonObject h) {
        if (!h.has("effects")) return Collections.emptyList();
        List<Effect> out = new ArrayList<>();
        for (JsonElement e : h.getAsJsonArray("effects")) {
            JsonObject o = e.getAsJsonObject();
            out.add(new Effect(new ResourceLocation(o.get("id").getAsString()), o.has("ticks") ? o.get("ticks").getAsInt() : 40,
                    o.has("amp") ? o.get("amp").getAsInt() : 0));
        }
        return out;
    }

    public static SpecialAttack parse(ResourceLocation id, JsonObject j) {
        List<Hit> hits = new ArrayList<>();
        for (JsonElement e : j.getAsJsonArray("hits")) {
            JsonObject h = e.getAsJsonObject();
            hits.add(new Hit(h.get("tick").getAsInt(), h.get("share").getAsFloat(),
                    Shape.valueOf(h.has("shape") ? h.get("shape").getAsString().toUpperCase(Locale.ROOT) : "TARGET"),
                    h.has("range") ? h.get("range").getAsFloat() : 3.5f,
                    h.has("knockback") ? h.get("knockback").getAsFloat() : 0f,
                    h.has("launch") ? h.get("launch").getAsFloat() : 0f,
                    h.has("fire") ? h.get("fire").getAsInt() : 0,
                    h.has("pull") ? h.get("pull").getAsFloat() : 0f,
                    flag(h, "pierce"),
                    h.has("wounded") ? h.get("wounded").getAsFloat() : 1f,
                    effects(h),
                    flag(h, "unblockable"), flag(h, "shieldbreak"), flag(h, "dismount")));
        }
        float total = 0;
        for (Hit h : hits) total += h.share();
        if (Math.abs(total - 1f) > 0.01f) BromaxBattle.LOGGER.warn("Special {}: hit shares add up to {}, not 1", id, total);
        List<Step> steps = new ArrayList<>();
        if (j.has("steps")) for (JsonElement e : j.getAsJsonArray("steps")) {
            JsonObject st = e.getAsJsonObject();
            steps.add(new Step(st.get("tick").getAsInt(), st.get("do").getAsString(), st));
        }
        return new SpecialAttack(id, new ResourceLocation(j.get("animation").getAsString()), j.get("duration").getAsInt(), hits, steps);
    }
}
