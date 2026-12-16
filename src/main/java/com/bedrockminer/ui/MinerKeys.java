package com.bedrockminer.ui;

import com.bedrockminer.Settings;
import com.bedrockminer.logic.Miner;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class MinerKeys {
    public static final KeyMapping OPEN = mapping("open", InputConstants.KEY_B);
    private static final KeyMapping TOGGLE = mapping("toggle", InputConstants.UNKNOWN.getValue());
    static final KeyMapping MINE = mapping("mine", InputConstants.UNKNOWN.getValue());
    public static final List<KeyMapping> ALL = List.of(OPEN, TOGGLE, MINE);

    private MinerKeys() {}

    private static KeyMapping mapping(String name, int key) {
        return new KeyMapping("key.bedrockminer." + name, key, KeyMapping.Category.MISC);
    }

    static String label(KeyMapping mapping) {
        if (mapping == OPEN) return "打开设置";
        if (mapping == TOGGLE) return "模组总开关";
        return "破除 / 追加目标";
    }

    private static boolean clicked(KeyMapping key) {
        // Coalesce repeated events in one tick so a toggle cannot undo itself.
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return pressed;
    }

    public static void handleInput(Minecraft mc) {
        boolean open = clicked(OPEN);
        boolean toggle = clicked(TOGGLE);
        boolean mine = clicked(MINE);
        if (!open && !toggle && !mine) return;
        if (mc.player == null || mc.level == null || mc.gameMode == null
                || mc.gui.screen() != null || mc.gui.overlay() != null) return;
        if (open) {
            mc.gui.setScreen(new MinerScreen(null));
            return;
        }

        Settings settings = Settings.INSTANCE;
        if (toggle) {
            settings.enabled = !settings.enabled;
            settings.save();
            mc.player.sendOverlayMessage(Component.literal(settings.enabled ? "模组已开启" : "模组已关闭"));
        } else if (!settings.enabled) {
            mc.player.sendOverlayMessage(Component.literal("模组已关闭"));
        } else if (!Miner.startTarget(mc)) {
            String hint = settings.automatic ? "请在生存模式下瞄准末地传送门框架或基岩" : "请瞄准目标上由拉杆供电的朝上活塞";
            mc.player.sendOverlayMessage(Component.literal(hint));
        }
    }
}
