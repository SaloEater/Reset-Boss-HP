package com.saloeater.entity_reset_hp.resethp;

import com.saloeater.entity_reset_hp.EntityResetHP;
import com.saloeater.entity_reset_hp.config.ServerConfig;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.time.Instant;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class MobResetHP {
    private Map<UUID, Long> playerInteractionTimestamps = new HashMap<>();
    private Map<UUID, Long> playerDeathTimestamps = new HashMap<>();
    private Map<UUID, String> playerDeathDimensions = new HashMap<>();

    public void updatePlayerInteractionTimestamp(Player player, long nano) {
        playerInteractionTimestamps.put(player.getUUID(), nano);
    }

    public Map<UUID, Long> getPlayersWhoInteracted() {
        return playerInteractionTimestamps;
    }

    public void insertPlayerInteractionTimestamp(UUID uuid, long timestamp) {
        playerInteractionTimestamps.put(uuid, timestamp);
    }

    public Map<UUID, Long> getPlayerDeathTimestamps() {
        return playerDeathTimestamps;
    }

    public void insertPlayerDeathTimestamp(UUID uuid, long timestamp) {
        playerDeathTimestamps.put(uuid, timestamp);
    }

    public Map<UUID, String> getPlayerDeathDimensions() {
        return playerDeathDimensions;
    }

    public void insertPlayerDeathDimension(UUID uuid, String dimension) {
        playerDeathDimensions.put(uuid, dimension);
    }

    public void onPlayerDeath(LivingEntity mob, Player player, long timestamp, ResourceKey<Level> playerDimension) {
        playerDeathTimestamps.put(player.getUUID(), timestamp);
        playerDeathDimensions.put(player.getUUID(), playerDimension.location().toString());
        tryToResetHP(mob);
    }

    public void onPlayerDeathPending(LivingEntity mob, UUID playerUUID, long timestamp, String dimension) {
        if (playerUUID != null) {
            playerDeathTimestamps.put(playerUUID, timestamp);
            playerDeathDimensions.put(playerUUID, dimension);
        }
        tryToResetHP(mob);
    }

    public void checkPendingReset(LivingEntity mob) {
        tryToResetHP(mob);
    }

    public void resetHPToMax(LivingEntity mob) {
        float oldHealth = mob.getHealth();
        float maxHealth = mob.getMaxHealth();

        float percentageRestored = ServerConfig.PERCENTAGE_RESTORED.get();
        float missingHealth = maxHealth - oldHealth;
        float newHealth = oldHealth + (missingHealth * (percentageRestored / 100.0f));

        mob.setHealth(newHealth);
        EntityResetHP.LOGGER.info("Reset HP for {} from {}/{} to {}/{}",
                mob.getType().getDescription().getString(),
                String.format("%.1f", oldHealth),
                String.format("%.1f", maxHealth),
                String.format("%.1f", maxHealth),
                String.format("%.1f", maxHealth));
    }

    public void clearAllData() {
        playerInteractionTimestamps.clear();
        playerDeathTimestamps.clear();
        playerDeathDimensions.clear();
    }

    public boolean hasPendingData() {
        return !playerInteractionTimestamps.isEmpty() && !playerDeathTimestamps.isEmpty();
    }

    private void removeExpiredInteractions() {
        int timeoutSeconds = ServerConfig.COMBAT_TIMEOUT_SECONDS.get();
        if (timeoutSeconds < 0) {
            // No timeout configured
            return;
        }

        long currentTimestamp = Instant.now().getEpochSecond();
        long timeoutThreshold = currentTimestamp - timeoutSeconds;

        // Remove expired interactions
        int removedCount = 0;
        Iterator<Map.Entry<UUID, Long>> iterator = playerInteractionTimestamps.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            if (entry.getValue() < timeoutThreshold) {
                iterator.remove();
                // Also remove corresponding death timestamp if it exists
                playerDeathTimestamps.remove(entry.getKey());
                playerDeathDimensions.remove(entry.getKey());
                removedCount++;
            }
        }

        if (removedCount > 0 && ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
            EntityResetHP.LOGGER.debug("Removed {} expired player interaction(s) (timeout: {}s)",
                    removedCount, timeoutSeconds);
        }
    }

    private boolean isValidPlayerDeath(UUID playerUUID, String mobDimension, boolean sameDimensionOnly) {
        if (!playerDeathTimestamps.containsKey(playerUUID)) {
            return false;
        }

        long hitTimestamp = playerInteractionTimestamps.get(playerUUID);
        long deathTimestamp = playerDeathTimestamps.get(playerUUID);

        // Check if the player died after hitting the mob
        if (deathTimestamp < hitTimestamp) {
            return false;
        }

        // Check dimension if required
        if (sameDimensionOnly) {
            String deathDimension = playerDeathDimensions.get(playerUUID);
            if (deathDimension == null || !deathDimension.equals(mobDimension)) {
                return false;
            }
        }

        return true;
    }

    private void clearDataAndAct(LivingEntity mob) {
        ResourceLocation entityId = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        if (entityId != null && ServerConfig.MOB_TO_DESPAWN.get().contains(entityId.toString())) {
            EntityResetHP.LOGGER.info("Despawning {} (UUID: {})",
                    mob.getType().getDescription().getString(), mob.getUUID());
            mob.discard();
        } else {
            resetHPToMax(mob);
        }
        playerInteractionTimestamps.clear();
        playerDeathTimestamps.clear();
        playerDeathDimensions.clear();
    }

    private void tryToResetHP(LivingEntity mob) {
        // First, remove any expired interactions based on timeout config
        removeExpiredInteractions();

        if (playerInteractionTimestamps.isEmpty()) {
            return;
        }

        boolean sameDimensionOnly = ServerConfig.SAME_DIMENSION_ONLY.get();
        String mobDimension = mob.level().dimension().location().toString();
        ServerConfig.ResetMode resetMode = ServerConfig.RESET_MODE.get();

        if (resetMode == ServerConfig.ResetMode.ANY_PLAYER_DIES) {
            // Reset if ANY player who attacked the mob has died (after hitting, in correct dimension)
            for (UUID playerUUID : playerInteractionTimestamps.keySet()) {
                if (isValidPlayerDeath(playerUUID, mobDimension, sameDimensionOnly)) {
                    clearDataAndAct(mob);
                    return;
                }
            }
        } else {
            // Reset only if ALL players who attacked the mob have died
            for (UUID playerUUID : playerInteractionTimestamps.keySet()) {
                if (!isValidPlayerDeath(playerUUID, mobDimension, sameDimensionOnly)) {
                    return; // At least one player hit the mob after his death
                }
            }

            // All players who hit the mob have died and didn't hit it again
            clearDataAndAct(mob);
        }
    }
}
