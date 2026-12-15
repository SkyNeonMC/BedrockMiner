package com.bedrockminer.ui;

import com.bedrockminer.Settings;
import com.bedrockminer.logic.Miner;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class MinerKeys {
    public static final KeyMapping OPEN = new KeyMapping("key.bedrockminer.open", InputConstants.KEY_B,
            KeyMapping.Category.MISC);
    private static final KeyMapping TOGGLE = new KeyMapping("key.bedrockminer.toggle", InputConstants.UNKNOWN.getValue(),
            KeyMapping.Category.MISC);
    private static final KeyMapping MINE = new KeyMapping("key.bedrockminer.mine", InputConstants.UNKNOWN.getValue(),
            KeyMapping.Category.MISC);
    public static final List<KeyMapping> ALL = List.of(OPEN, TOGGLE, MINE);

    private MinerKeys() {}

    public static void handleInput(Minecraft mc) {
        for (KeyMapping key : ALL) {
            while (key.consumeClick()) {
                if (mc.player == null || mc.gameMode == null || mc.gui.screen() != null || mc.gui.overlay() != null) {
                    continue;
                }
                if (key == OPEN) {
                    mc.gui.setScreen(new MinerScreen());
                } else if (key == TOGGLE) {
                    Settings settings = Settings.INSTANCE;
                    settings.enabled = !settings.enabled;
                    settings.save();
                    mc.player.sendOverlayMessage(Component.literal(settings.enabled ? "破基岩已开启" : "破基岩已关闭"));
                } else if (Settings.INSTANCE.enabled) {
                    Miner.startTarget(mc);
                }
            }
        }
    }
}
