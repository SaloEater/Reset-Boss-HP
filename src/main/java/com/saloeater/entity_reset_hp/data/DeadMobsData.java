package com.saloeater.entity_reset_hp.data;

import com.saloeater.entity_reset_hp.EntityResetHP;
import com.saloeater.entity_reset_hp.config.ServerConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DeadMobsData extends SavedData {
    private static final String DATA_NAME = "entity_reset_hp_dead_mobs";

    // Map of dead mob UUID -> set of player UUIDs who need to clean it up
    private final Map<UUID, Set<UUID>> deadMobs = new ConcurrentHashMap<>();

    public DeadMobsData() {
        super();
    }

    public DeadMobsData(CompoundTag tag) {
        super();
        loadTag(tag);
    }

    public static DeadMobsData load(CompoundTag tag) {
        return new DeadMobsData(tag);
    }

    private void loadTag(CompoundTag tag) {
        deadMobs.clear();

        ListTag mobsList = tag.getList("dead_mobs", Tag.TAG_COMPOUND);
        for (int i = 0; i < mobsList.size(); i++) {
            CompoundTag mobEntry = mobsList.getCompound(i);

            UUID mobUUID = mobEntry.getUUID("mob_uuid");
            Set<UUID> playerUUIDs = ConcurrentHashMap.newKeySet();

            ListTag playersList = mobEntry.getList("players", Tag.TAG_COMPOUND);
            for (int j = 0; j < playersList.size(); j++) {
                CompoundTag playerEntry = playersList.getCompound(j);
                UUID playerUUID = playerEntry.getUUID("player_uuid");
                playerUUIDs.add(playerUUID);
            }

            if (!playerUUIDs.isEmpty()) {
                deadMobs.put(mobUUID, playerUUIDs);
            }
        }

        if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
            EntityResetHP.LOGGER.debug("Loaded {} dead mob(s) from saved data", deadMobs.size());
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag mobsList = new ListTag();

        for (Map.Entry<UUID, Set<UUID>> entry : deadMobs.entrySet()) {
            CompoundTag mobEntry = new CompoundTag();
            mobEntry.putUUID("mob_uuid", entry.getKey());

            ListTag playersList = new ListTag();
            for (UUID playerUUID : entry.getValue()) {
                CompoundTag playerEntry = new CompoundTag();
                playerEntry.putUUID("player_uuid", playerUUID);
                playersList.add(playerEntry);
            }

            mobEntry.put("players", playersList);
            mobsList.add(mobEntry);
        }

        tag.put("dead_mobs", mobsList);

        if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
            EntityResetHP.LOGGER.debug("Saved {} dead mob(s) to saved data", deadMobs.size());
        }

        return tag;
    }

    public static DeadMobsData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                DeadMobsData::load,
                DeadMobsData::new,
                DATA_NAME
        );
    }

    public Map<UUID, Set<UUID>> getDeadMobs() {
        return deadMobs;
    }

    public void addDeadMob(UUID mobUUID, Set<UUID> playerUUIDs) {
        deadMobs.put(mobUUID, playerUUIDs);
        setDirty();
    }

    public void removeDeadMob(UUID mobUUID) {
        deadMobs.remove(mobUUID);
        setDirty();
    }

    public void removePlayerFromDeadMob(UUID mobUUID, UUID playerUUID) {
        Set<UUID> players = deadMobs.get(mobUUID);
        if (players != null) {
            players.remove(playerUUID);
            if (players.isEmpty()) {
                deadMobs.remove(mobUUID);
            }
            setDirty();
        }
    }
}
