package com.saloeater.entity_reset_hp.resethp;

import java.util.UUID;

public class PendingDeathNotification {
    private final UUID playerUUID;
    private final long timestamp;
    private final String dimension;

    public PendingDeathNotification(UUID playerUUID, long timestamp, String dimension) {
        this.playerUUID = playerUUID;
        this.timestamp = timestamp;
        this.dimension = dimension;
    }

    public UUID getPlayerUUID() {
        return playerUUID;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getDimension() {
        return dimension;
    }
}
