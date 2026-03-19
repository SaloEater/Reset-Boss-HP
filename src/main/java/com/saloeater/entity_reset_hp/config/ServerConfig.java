package com.saloeater.entity_reset_hp.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public class ServerConfig {
    public static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MOB_TO_RESET_HP;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MOB_TO_DESPAWN;
    public static final ForgeConfigSpec.EnumValue<ResetMode> RESET_MODE;
    public static final ForgeConfigSpec.IntValue COMBAT_TIMEOUT_SECONDS;
    public static final ForgeConfigSpec.BooleanValue SAME_DIMENSION_ONLY;
    public static final ForgeConfigSpec.BooleanValue RESET_ON_LOGOUT;
    public static final ForgeConfigSpec.BooleanValue ENABLE_DEBUG_LOGGING;
    public static final ForgeConfigSpec.IntValue PERCENTAGE_RESTORED;

    public enum ResetMode {
        ANY_PLAYER_DIES,
        ALL_PLAYERS_DIE
    }

    static {
        BUILDER.push("Mob Reset HP Configuration");

        MOB_TO_RESET_HP = BUILDER
                .comment("List of mob entity IDs that should have HP reset when players who damaged them die or logout (if enabled).",
                        "Format: \"minecraft:zombie\", \"minecraft:skeleton\", etc.",
                        "Default: [\"minecraft:wither\", \"minecraft:ender_dragon\", \"minecraft:warden\", \"minecraft:elder_guardian\"]")
                .defineList("mob_to_reset_hp",
                        List.of("minecraft:wither", "minecraft:ender_dragon", "minecraft:warden", "minecraft:elder_guardian"),
                        obj -> obj instanceof String);

        MOB_TO_DESPAWN = BUILDER
                .comment("List of mob entity IDs that should be despawned (silently removed) when players who damaged them die or logout (if enabled).",
                        "Format: \"minecraft:zombie\", \"minecraft:skeleton\", etc.",
                        "Default: [] (empty)")
                .defineList("mob_to_despawn",
                        List.of(),
                        obj -> obj instanceof String);

        RESET_MODE = BUILDER
                .comment("When should the mob reset its HP?",
                        "ANY_PLAYER_DIES - Reset HP when any player who attacked the mob dies or logs out (if enabled)",
                        "ALL_PLAYERS_DIE - Reset HP only when all players who attacked the mob die or log out (if enabled)",
                        "Default: ALL_PLAYERS_DIE")
                .defineEnum("reset_mode", ResetMode.ALL_PLAYERS_DIE);

        COMBAT_TIMEOUT_SECONDS = BUILDER
                .comment("Combat timeout in seconds. After this time with no damage, player interactions are forgotten.",
                        "-1 = No timeout (combat never expires)",
                        "> 0 = Combat expires after X seconds of no damage",
                        "Default: -1 (no timeout)")
                .defineInRange("combat_timeout_seconds", -1, -1, Integer.MAX_VALUE);

        SAME_DIMENSION_ONLY = BUILDER
                .comment("Should HP reset only trigger if player dies in the same dimension where they fought the mob?",
                        "true = Player must die in the same dimension as the combat",
                        "false = Player death in any dimension triggers reset",
                        "Default: true")
                .define("same_dimension_only", true);

        RESET_ON_LOGOUT = BUILDER
                .comment("Should boss HP reset when a player logs out?",
                        "true = Boss HP resets when player logs out (does not apply to singleplayer)",
                        "false = Boss HP only resets on player death, not logout",
                        "Default: false")
                .define("reset_on_logout", false);

        ENABLE_DEBUG_LOGGING = BUILDER
                .comment("Enable debug logging for troubleshooting and monitoring.",
                        "true = Log detailed information about capability attachments, player interactions, and resets",
                        "false = Only log HP reset events (minimal logging)",
                        "Default: false")
                .define("enable_debug_logging", false);

        PERCENTAGE_RESTORED = BUILDER
                .comment("Percentage of HP to restore when a reset is triggered.",
                        "Value should be between 0 and 100.",
                        "Default: 100")
                .defineInRange("percentage_restored", 50, 0, 100);

        BUILDER.pop();
        SPEC = BUILDER.build();
    }
}
