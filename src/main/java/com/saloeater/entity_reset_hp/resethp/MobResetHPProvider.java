package com.saloeater.entity_reset_hp.resethp;

import com.saloeater.entity_reset_hp.EntityResetHP;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class MobResetHPProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
    public static final ResourceLocation IDENTIFIER = new ResourceLocation(EntityResetHP.MODID, "mob_reset_hp");
    public static final Capability<MobResetHP> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {});

    private MobResetHP resetHP = null;
    private final LazyOptional<MobResetHP> optional = LazyOptional.of(this::createResetHP);

    private @NotNull MobResetHP createResetHP() {
        if (this.resetHP == null) {
            resetHP = new MobResetHP();
        }

        return resetHP;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == CAPABILITY) {
            return optional.cast();
        }

        return LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        if (resetHP == null) {
            return new CompoundTag();
        }
        var tag = new CompoundTag();

        // Serialize interaction timestamps
        var interactionTimestamps = resetHP.getPlayersWhoInteracted();
        var interactionUUIDs = interactionTimestamps.keySet().toArray();
        for (int i = 0; i < interactionTimestamps.size(); i++) {
            var uuid = interactionUUIDs[i];
            var timestamp = interactionTimestamps.get(uuid);
            tag.putString("interaction_player_" + i, uuid.toString());
            tag.putLong("interaction_timestamp_" + i, timestamp);
        }
        tag.putInt("interaction_size", interactionTimestamps.size());

        // Serialize death timestamps
        var deathTimestamps = resetHP.getPlayerDeathTimestamps();
        var deathUUIDs = deathTimestamps.keySet().toArray();
        for (int i = 0; i < deathTimestamps.size(); i++) {
            var uuid = deathUUIDs[i];
            var timestamp = deathTimestamps.get(uuid);
            tag.putString("death_player_" + i, uuid.toString());
            tag.putLong("death_timestamp_" + i, timestamp);
        }
        tag.putInt("death_size", deathTimestamps.size());

        // Serialize death dimensions
        var deathDimensions = resetHP.getPlayerDeathDimensions();
        var dimensionUUIDs = deathDimensions.keySet().toArray();
        for (int i = 0; i < deathDimensions.size(); i++) {
            var uuid = dimensionUUIDs[i];
            var dimension = deathDimensions.get(uuid);
            tag.putString("dimension_player_" + i, uuid.toString());
            tag.putString("dimension_" + i, dimension);
        }
        tag.putInt("dimension_size", deathDimensions.size());

        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        if (resetHP == null) {
            createResetHP();
        }

        // Deserialize interaction timestamps
        var interactionSize = nbt.getInt("interaction_size");
        for (int i = 0; i < interactionSize; i++) {
            var uuid = nbt.getString("interaction_player_" + i);
            var timestamp = nbt.getLong("interaction_timestamp_" + i);
            resetHP.insertPlayerInteractionTimestamp(UUID.fromString(uuid), timestamp);
        }

        // Deserialize death timestamps
        var deathSize = nbt.getInt("death_size");
        for (int i = 0; i < deathSize; i++) {
            var uuid = nbt.getString("death_player_" + i);
            var timestamp = nbt.getLong("death_timestamp_" + i);
            resetHP.insertPlayerDeathTimestamp(UUID.fromString(uuid), timestamp);
        }

        // Deserialize death dimensions
        var dimensionSize = nbt.getInt("dimension_size");
        for (int i = 0; i < dimensionSize; i++) {
            var uuid = nbt.getString("dimension_player_" + i);
            var dimension = nbt.getString("dimension_" + i);
            resetHP.insertPlayerDeathDimension(UUID.fromString(uuid), dimension);
        }
    }
}
