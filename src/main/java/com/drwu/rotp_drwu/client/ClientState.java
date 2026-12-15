package com.drwu.rotp_drwu.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.drwu.rotp_drwu.network.DrWuNetwork;

/** What form each nearby entity is in, as told by the server: entityId -> {state, targetId}. */
public final class ClientState {
    public static final Map<Integer, int[]> STATES = new HashMap<>();
    /** Entities whose hitbox has to be recomputed (done on the client tick, where the world is available). */
    public static final Set<Integer> DIRTY = new HashSet<>();

    private ClientState() {}

    public static void set(int entityId, int state, int target) {
        if (state == 0) {
            STATES.remove(entityId);
        } else {
            STATES.put(entityId, new int[] { state, target });
        }
        DIRTY.add(entityId);
    }

    public static int stateOf(int entityId) {
        int[] s = STATES.get(entityId);
        return s == null ? 0 : s[0];
    }

    /** Is this entity currently a gravel swarm (tiny hitbox)? */
    public static boolean isGravelBody(int entityId) {
        int s = stateOf(entityId);
        return s == DrWuNetwork.DUST || s == DrWuNetwork.INFILTRATE;
    }
}
