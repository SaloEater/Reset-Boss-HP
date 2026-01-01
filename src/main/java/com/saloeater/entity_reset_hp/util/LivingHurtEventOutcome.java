package com.saloeater.entity_reset_hp.util;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public record LivingHurtEventOutcome(LivingEntity mob, Player player) {
}
