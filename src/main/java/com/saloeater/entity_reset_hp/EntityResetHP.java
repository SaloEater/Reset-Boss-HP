package com.saloeater.entity_reset_hp;

import com.saloeater.entity_reset_hp.config.ServerConfig;
import com.saloeater.entity_reset_hp.events.ServerEvents;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(EntityResetHP.MODID)
public class EntityResetHP
{
    public static final String MODID = "entity_reset_hp";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EntityResetHP()
    {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, "entity_reset_hp-server.toml");

        var forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.register(ServerEvents.class);
        forgeBus.register(this);
    }
}
