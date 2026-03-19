package com.saloeater.entity_reset_hp.events;

import com.saloeater.entity_reset_hp.EntityResetHP;
import com.saloeater.entity_reset_hp.config.ServerConfig;
import com.saloeater.entity_reset_hp.data.DeadMobsData;
import com.saloeater.entity_reset_hp.resethp.MobResetHPProvider;
import com.saloeater.entity_reset_hp.resethp.PendingDeathNotification;
import com.saloeater.entity_reset_hp.resethp.PlayerResetHPProvider;
import com.saloeater.entity_reset_hp.util.LivingHurtEventOutcome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = EntityResetHP.MODID, value = Dist.DEDICATED_SERVER, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ServerEvents {
    // Map of mob UUID -> list of pending death notifications
    private static final Map<UUID, List<PendingDeathNotification>> PENDING_DEATH_NOTIFICATIONS = new ConcurrentHashMap<>();

    public static void addPendingDeathNotification(UUID mobUUID, PendingDeathNotification notification) {
        PENDING_DEATH_NOTIFICATIONS.computeIfAbsent(mobUUID, k -> new ArrayList<>()).add(notification);
        if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
            EntityResetHP.LOGGER.debug("Added pending death notification for mob {} (player: {})",
                    mobUUID, notification.getPlayerUUID());
        }
    }

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.register(MobResetHPProvider.class);
        event.register(PlayerResetHPProvider.class);
    }

    @SubscribeEvent
    public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof LivingEntity living && isConfiguredMobEntity(living)) {
            if (!living.getCapability(MobResetHPProvider.CAPABILITY).isPresent()) {
                event.addCapability(MobResetHPProvider.IDENTIFIER, new MobResetHPProvider());
                if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                    EntityResetHP.LOGGER.debug("Attached MobResetHPProvider to {} (UUID: {})",
                            living.getType().getDescription().getString(), living.getUUID());
                }
            }
        }
        if (event.getObject() instanceof ServerPlayer player && !player.getCapability(PlayerResetHPProvider.CAPABILITY).isPresent()) {
            event.addCapability(PlayerResetHPProvider.IDENTIFIER, new PlayerResetHPProvider());
            if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                EntityResetHP.LOGGER.debug("Attached PlayerResetHPProvider to player (UUID: {})", player.getUUID());
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        Entity whoWasHurt = event.getEntity();
        var whoHurt = event.getSource().getEntity();
        var outcomeO = calculateLivingHurtEventOutcome(whoWasHurt, whoHurt);
        if (outcomeO.isEmpty()) {
            return;
        }
        var outcome = outcomeO.get();

        LivingEntity mob = outcome.mob();
        Player player = outcome.player();
        long timestamp = getSecondTimestamp();

        mob.getCapability(MobResetHPProvider.CAPABILITY).ifPresent(cap -> {
            cap.updatePlayerInteractionTimestamp(player, timestamp);
            if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                EntityResetHP.LOGGER.debug("Player {} attacked mob {} - recording interaction",
                        player.getName().getString(), mob.getType().getDescription().getString());
            }
        });

        player.getCapability(PlayerResetHPProvider.CAPABILITY).ifPresent(cap -> {
            cap.addMobThatWasHit(mob, timestamp);
        });
    }

    private static Optional<LivingHurtEventOutcome> calculateLivingHurtEventOutcome(Entity whoWasHurt, Entity whoHurt) {
        if (whoWasHurt instanceof Player player) {
            return calculatePlayerHurtEventOutcome(player, whoHurt);
        }

        return calculateMobHurtEventOutcome(whoWasHurt, whoHurt);
    }

    private static Optional<LivingHurtEventOutcome> calculateMobHurtEventOutcome(Entity whoWasHurt, Entity whoHurt) {
        if (!(whoWasHurt instanceof LivingEntity mob) || !isConfiguredMobEntity(mob)) {
            return Optional.empty();
        }

        if (whoHurt instanceof Player player) {
            return Optional.of(new LivingHurtEventOutcome(mob, player));
        }

        var player = mob.level().getNearestPlayer(mob, -1);
        if (player != null) {
            return Optional.of(new LivingHurtEventOutcome(mob, player));
        }

        player = getFirstPlayerAtAnyLevel(mob);
        if (player != null) {
            return Optional.of(new LivingHurtEventOutcome(mob, player));
        }

        return Optional.empty();
    }

    private static Player getFirstPlayerAtAnyLevel(LivingEntity mob) {
        var server = mob.level().getServer();
        var levels = server.getAllLevels();
        for (var level : levels) {
            var players = level.players();
            if (!players.isEmpty()) {
                return players.get(0);
            }
        }
        return null;
    }

    private static Optional<LivingHurtEventOutcome> calculatePlayerHurtEventOutcome(Player player, Entity whoHurt) {
        if (whoHurt instanceof LivingEntity mob && isConfiguredMobEntity(mob)) {
            return Optional.of(new LivingHurtEventOutcome(mob, player));
        }
        return Optional.empty();
    }

    private static long getSecondTimestamp() {
        return Instant.now().getEpochSecond();
    }

    private static boolean isConfiguredMobEntity(LivingEntity entity) {
        if (entity instanceof Player) {
            return false;
        }

        ResourceLocation entityId = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (entityId == null) {
            return false;
        }

        String entityIdString = entityId.toString();
        return ServerConfig.MOB_TO_RESET_HP.get().contains(entityIdString)
                || ServerConfig.MOB_TO_DESPAWN.get().contains(entityIdString);
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        UUID playerUUID = player.getUUID();
        var server = player.getServer();
        if (server == null) return;

        DeadMobsData deadMobsData = DeadMobsData.get(server);

        // Clean up dead mobs from player's tracking list and update dead mobs data
        player.getCapability(PlayerResetHPProvider.CAPABILITY).ifPresent(cap -> {
            Set<UUID> mobsToCleanup = new HashSet<>();

            // Find all dead mobs this player needs to clean up
            for (Map.Entry<UUID, Set<UUID>> entry : deadMobsData.getDeadMobs().entrySet()) {
                UUID deadMobUUID = entry.getKey();
                Set<UUID> playersNeedingCleanup = entry.getValue();

                if (playersNeedingCleanup.contains(playerUUID)) {
                    mobsToCleanup.add(deadMobUUID);
                }
            }

            // Remove dead mobs from player's tracking list
            if (!mobsToCleanup.isEmpty()) {
                int removedCount = cap.cleanupDeadMobs(mobsToCleanup);

                if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                    EntityResetHP.LOGGER.debug("Cleaned up {} dead mob(s) from player {} tracking list",
                            removedCount, player.getName().getString());
                }

                // Remove this player from each dead mob's cleanup set
                for (UUID deadMobUUID : mobsToCleanup) {
                    Set<UUID> playersNeedingCleanup = deadMobsData.getDeadMobs().get(deadMobUUID);
                    if (playersNeedingCleanup != null) {
                        playersNeedingCleanup.remove(playerUUID);

                        // If no more players need cleanup, remove the mob from saved data
                        if (playersNeedingCleanup.isEmpty()) {
                            deadMobsData.removeDeadMob(deadMobUUID);
                            if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                                EntityResetHP.LOGGER.debug("Removed dead mob {} from cleanup map (all players cleaned up)",
                                        deadMobUUID);
                            }
                        } else {
                            // Mark as dirty since we modified the set
                            deadMobsData.setDirty();
                        }
                    }
                }
            }
        });
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();

        // Check if this is singleplayer and if we should skip reset
        var server = player.getServer();
        if (server != null && server.isSingleplayer()) {
            if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                EntityResetHP.LOGGER.debug("Player {} logged out from singleplayer - skipping HP reset (world pauses)",
                        player.getName().getString());
            }
            return;
        }

        // Check if reset on logout is enabled
        if (!ServerConfig.RESET_ON_LOGOUT.get()) {
            if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                EntityResetHP.LOGGER.debug("Player {} logged out - skipping HP reset (reset_on_logout is disabled)",
                        player.getName().getString());
            }
            return;
        }

        if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
            EntityResetHP.LOGGER.debug("Player {} logged out - notifying mobs they hit", player.getName().getString());
        }
        player.getCapability(PlayerResetHPProvider.CAPABILITY).ifPresent(cap -> {
            cap.notifyMobsThatWereHit(player, getSecondTimestamp());
        });
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        Entity entity = event.getEntity();

        // Handle player death
        if (entity instanceof Player player) {
            if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                EntityResetHP.LOGGER.debug("Player {} died - notifying mobs they hit", player.getName().getString());
            }
            player.getCapability(PlayerResetHPProvider.CAPABILITY).ifPresent(cap -> {
                cap.notifyMobsThatWereHit(player, getSecondTimestamp());
            });
            return;
        }

        // Handle configured mob death - clear tracking data and remove from all players
        if (entity instanceof LivingEntity mob && isConfiguredMobEntity(mob)) {
            UUID mobUUID = mob.getUUID();

            if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                EntityResetHP.LOGGER.debug("Configured mob {} died - clearing all tracking data",
                        mob.getType().getDescription().getString());
            }

            // Get list of players who interacted with this mob before clearing
            mob.getCapability(MobResetHPProvider.CAPABILITY).ifPresent(cap -> {
                var playerUUIDs = new HashSet<>(cap.getPlayersWhoInteracted().keySet());

                // Track which players need to clean up this dead mob
                Set<UUID> playersNeedingCleanup = ConcurrentHashMap.newKeySet();

                // Remove this mob from each ONLINE player's tracking list
                var server = mob.getServer();
                if (server != null) {
                    for (UUID playerUUID : playerUUIDs) {
                        var player = server.getPlayerList().getPlayer(playerUUID);
                        if (player != null) {
                            // Player is online - clean up immediately
                            player.getCapability(PlayerResetHPProvider.CAPABILITY).ifPresent(playerCap -> {
                                playerCap.removeMob(mobUUID);
                            });
                        } else {
                            // Player is offline - mark for cleanup on login
                            playersNeedingCleanup.add(playerUUID);
                        }
                    }

                    // Only add to saved data if there are offline players who need cleanup
                    if (!playersNeedingCleanup.isEmpty()) {
                        DeadMobsData deadMobsData = DeadMobsData.get(server);
                        deadMobsData.addDeadMob(mobUUID, playersNeedingCleanup);
                        if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                            EntityResetHP.LOGGER.debug("Added dead mob {} to cleanup map for {} offline player(s)",
                                    mobUUID, playersNeedingCleanup.size());
                        }
                    }
                }

                // Clear the mob's capability data
                cap.clearAllData();
            });

            // Remove from pending death notifications (if any)
            PENDING_DEATH_NOTIFICATIONS.remove(mobUUID);
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevelEvent(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();

        // Check if this is a configured mob
        if (entity instanceof LivingEntity mob && isConfiguredMobEntity(mob)) {
            mob.getCapability(MobResetHPProvider.CAPABILITY).ifPresent(cap -> {
                // Apply pending death notifications from in-memory map
                UUID mobUUID = mob.getUUID();
                List<PendingDeathNotification> notifications = PENDING_DEATH_NOTIFICATIONS.remove(mobUUID);
                if (notifications != null && !notifications.isEmpty()) {
                    if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                        EntityResetHP.LOGGER.debug("Mob {} joined level with {} pending death notification(s) - applying now",
                                mob.getType().getDescription().getString(), notifications.size());
                    }
                    for (PendingDeathNotification notification : notifications) {
                        cap.onPlayerDeathPending(mob, notification.getPlayerUUID(),
                                notification.getTimestamp(), notification.getDimension());
                    }
                }

                // Check if mob has serialized death/interaction data (from previous session where reset was pending)
                if (cap.hasPendingData()) {
                    if (ServerConfig.ENABLE_DEBUG_LOGGING.get()) {
                        EntityResetHP.LOGGER.debug("Mob {} joined level with pending interaction/death data - checking reset conditions",
                                mob.getType().getDescription().getString());
                    }
                    // Re-trigger reset check with stored data
                    cap.checkPendingReset(mob);
                }
            });
        }
    }
}
