package com.minecraft.linkeddrains;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Create: Linked Drains 主类。
 *
 * <p>模组 ID 必须与 {@code gradle.properties} 的 {@code mod_id} 以及
 * {@code META-INF/neoforge.mods.toml} 的 {@code modId} 保持一致。</p>
 *
 * <p>后续的注册表、事件监听与网络包都从构造器挂到 {@code modEventBus}
 * 或 {@code NeoForge.EVENT_BUS} 上；当前只保留项目骨架。</p>
 */
@Mod(LinkedDrains.MODID)
public class LinkedDrains {
    public static final String MODID = "linked_drains";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LinkedDrains(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("[{}] Create: Linked Drains 已加载", MODID);
    }
}
