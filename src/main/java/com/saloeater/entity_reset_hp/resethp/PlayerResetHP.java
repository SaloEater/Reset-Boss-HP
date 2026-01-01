package com.saloeater.entity_reset_hp.resethp;

import com.saloeater.entity_reset_hp.events.ServerEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.*;

public class PlayerResetHP {
    private Map<UUID, Long> mobsThatWereHit = new HashMap<>();

    public void addMobThatWasHit(LivingEntity mob, long timestamp) {
        mobsThatWereHit.putIfAbsent(mob.getUUID(), timestamp);
    }

    public Map<UUID, Long> getMobsThatWereHit() {
        return mobsThatWereHit;
    }

    public void insertMobThatWasHit(UUID uuid, long timestamp) {
        mobsThatWereHit.put(uuid, timestamp);
    }

    public void removeMob(UUID mobUUID) {
        mobsThatWereHit.remove(mobUUID);
    }

    public int cleanupDeadMobs(Set<UUID> deadMobUUIDs) {
        int removedCount = 0;
        for (UUID deadMobUUID : deadMobUUIDs) {
            if (mobsThatWereHit.remove(deadMobUUID) != null) {
                removedCount++;
            }
        }
        return removedCount;
    }

    public void notifyMobsThatWereHit(Player player, long timestamp) {
        var server = player.level().getServer();
        var levels = server.getAllLevels();
        String playerDimension = player.level().dimension().location().toString();

        for (var mobUUID : mobsThatWereHit.keySet()) {
            LivingEntity mob = null;
            for (var level : levels) {
                var entity = level.getEntity(mobUUID);
                if (entity instanceof LivingEntity living) {
                    mob = living;
                    break;
                }
            }

            if (mob == null) {
                // Mob is not loaded - add pending notification for when it loads
                PendingDeathNotification notification = new PendingDeathNotification(
                        player.getUUID(), timestamp, playerDimension);
                ServerEvents.addPendingDeathNotification(mobUUID, notification);
                continue;
            }

            if (!mob.isAlive()) {
                // Mob is dead - skip it (should have been removed from tracking already)
                continue;
            }

            // Mob is loaded - notify immediately
            LivingEntity finalMob = mob;
            mob.getCapability(MobResetHPProvider.CAPABILITY).ifPresent(cap -> {
                cap.onPlayerDeath(finalMob, player, timestamp, player.level().dimension());
            });
        }
        mobsThatWereHit.clear();
    }
}
