package com.bromax.bromaxbattle.api;

import javax.annotation.Nullable;

/** Hooks for addons. */
public final class BhbApi {
    private BhbApi() {}

    private static volatile boolean externalDualWield = false;
    private static final ThreadLocal<BhbHitContext> CURRENT_HIT = new ThreadLocal<>();

    /**
     * Call once (any side, during mod construction) when an addon provides its own dual wielding.
     * BHB then stops alternating main-hand/off-hand on left click and treats every attack as a
     * main-hand attack.
     */
    public static void setDualWieldHandledExternally(boolean external) {
        externalDualWield = external;
    }

    public static boolean isDualWieldHandledExternally() {
        return externalDualWield;
    }

    /** The BHB hit being applied right now (server thread, inside the target's damage call), or null. */
    @Nullable
    public static BhbHitContext currentHit() {
        return CURRENT_HIT.get();
    }

    /** Internal: BHB brackets each hit it applies with begin/end. */
    public static void beginHit(BhbHitContext ctx) {
        CURRENT_HIT.set(ctx);
    }

    public static void endHit() {
        CURRENT_HIT.remove();
    }
}
