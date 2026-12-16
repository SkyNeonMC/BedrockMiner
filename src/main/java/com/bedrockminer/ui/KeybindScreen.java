package com.bedrockminer.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class KeybindScreen extends MinerPanel {
    private KeyMapping listening;
    private String warning;

    KeybindScreen(Screen parent) {
        super(parent, true);
    }

    @Override
    void addControls() {
        for (int i = 0; i < MinerKeys.ALL.size(); i++) {
            KeyMapping key = MinerKeys.ALL.get(i);
            int y = 60 + 30 * i;
            String value = key.isUnbound() ? "未绑定" : key.getTranslatedKeyMessage().getString();
            String label = MinerKeys.label(key) + "     " + (key == listening ? "按下新键" : value);
            button(0, y, span - 75, 24, label, PanelButton.Style.KEY, b -> {
                listening = key == listening ? null : key;
                warning = null;
                rebuildWidgets();
            }).select(key == listening);
            var reset = button(span - 69, y, 69, 24, "恢复默认", PanelButton.Style.KEY,
                    b -> assign(key, key.getDefaultKey()));
            reset.active = !key.isDefault();
        }
    }

    private void assign(KeyMapping key, InputConstants.Key input) {
        if (!input.equals(InputConstants.UNKNOWN)) {
            for (KeyMapping other : minecraft.options.keyMappings) {
                // Debug bindings require the debug modifier, e.g. F3+B.
                if (other != key && other.getCategory() != KeyMapping.Category.DEBUG && other.matches(input)) {
                    String name = Component.translatable(other.getName()).getString();
                    warning = "与「" + font.plainSubstrByWidth(name, span - 195) + "」冲突，请换键";
                    return;
                }
            }
        }
        key.setKey(input);
        KeyMapping.resetMapping();
        minecraft.options.save();
        cancelCapture();
    }

    private void cancelCapture() {
        listening = null;
        warning = null;
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (listening == null) return super.keyPressed(event);
        if (event.isEscape()) {
            cancelCapture();
        } else if (event.key() == InputConstants.KEY_BACKSPACE) {
            if (listening == MinerKeys.OPEN) warning = "请为打开设置保留一个按键";
            else assign(listening, InputConstants.UNKNOWN);
        } else {
            assign(listening, InputConstants.getKey(event));
        }
        return true;
    }

    @Override
    String hint() {
        if (warning != null) return warning;
        if (listening == null) return "点击要修改的操作，再按下新键";
        return listening == MinerKeys.OPEN ? "按 Esc 取消修改" : "按 Esc 取消，按退格键解除绑定";
    }
}
