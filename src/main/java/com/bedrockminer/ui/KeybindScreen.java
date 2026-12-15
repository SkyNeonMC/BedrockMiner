package com.bedrockminer.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class KeybindScreen extends Screen {
    private static final String[] LABELS = {"打开设置", "模组总开关", "破除 / 追加目标"};
    private final Screen parent;
    private KeyMapping listening;
    private String warning;
    private int left, top;

    KeybindScreen(Screen parent) {
        super(Component.literal("修改快捷键"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = width / 2 - 140;
        top = height / 2 - 80;
        for (int i = 0; i < MinerKeys.ALL.size(); i++) {
            KeyMapping key = MinerKeys.ALL.get(i);
            int y = top + 30 + 26 * i;
            Component label = key == listening ? Component.literal("按下新按键").withStyle(ChatFormatting.YELLOW)
                    : key.getTranslatedKeyMessage();
            addRenderableWidget(Button.builder(label, button -> {
                listening = key == listening ? null : key;
                warning = null;
                rebuildWidgets();
            }).bounds(left + 98, y, 109, 20).build());
            Button reset = addRenderableWidget(Button.builder(Component.literal("恢复默认"),
                    button -> assign(key, key.getDefaultKey())).bounds(left + 212, y, 68, 20).build());
            reset.active = !key.isDefault();
        }
        addRenderableWidget(Button.builder(Component.literal("完成"), button -> onClose())
                .bounds(left + 40, top + 138, 200, 20).build());
    }

    private void assign(KeyMapping key, InputConstants.Key input) {
        if (!input.equals(InputConstants.UNKNOWN)) {
            for (KeyMapping other : minecraft.options.keyMappings) {
                // Debug shortcuts require the debug modifier (e.g. F3+B).
                if (other != key && other.getCategory() != KeyMapping.Category.DEBUG && other.matches(input)) {
                    String name = Component.translatable(other.getName()).getString();
                    warning = "已分配给「" + font.plainSubstrByWidth(name, 140) + "」，请换键";
                    return;
                }
            }
        }
        key.setKey(input);
        KeyMapping.resetMapping();
        minecraft.options.save();
        listening = null;
        warning = null;
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (listening == null) return super.keyPressed(event);
        if (event.isEscape()) {
            listening = null;
            warning = null;
            rebuildWidgets();
        } else if (event.key() == InputConstants.KEY_BACKSPACE) {
            if (listening == MinerKeys.OPEN) warning = "请为打开设置保留一个按键";
            else assign(listening, InputConstants.UNKNOWN);
        } else {
            assign(listening, InputConstants.getKey(event));
        }
        return true;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int center = left + 140;
        graphics.fill(left - 10, top - 10, left + 290, top + 168, 0xDB16161A);
        graphics.outline(left - 10, top - 10, 300, 178, 0xFF646469);
        graphics.centeredText(font, title, center, top + 6, 0xFFFFFFFF);
        graphics.fill(left, top + 22, left + 280, top + 23, 0xFF515156);
        for (int i = 0; i < LABELS.length; i++) {
            graphics.text(font, LABELS[i], left, top + 36 + 26 * i, 0xFFFFFFFF);
        }
        String hint = "点击按键后按下新键，修改自动保存";
        if (listening == MinerKeys.OPEN) hint = "按 Esc 取消修改";
        else if (listening != null) hint = "按 Esc 取消，按退格键解除绑定";
        graphics.centeredText(font, warning == null ? hint : warning, center, top + 115,
                warning == null ? 0xFFD0D0D0 : 0xFFFF8888);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
