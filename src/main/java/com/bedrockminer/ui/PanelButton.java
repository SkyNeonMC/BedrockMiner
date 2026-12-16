package com.bedrockminer.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Keeps vanilla focus, narration, key activation, sound and click handling. */
final class PanelButton extends Button {
    enum Style { TAB, SWITCH, KEY, ACTION }
    static final int ACCENT = 0xFF69E3C3;
    static final int TEXT = 0xFFF2F6FA;
    static final int MUTED = 0xFFB0BCC9;

    private final Style style;
    private final ItemStack icon;
    private final String label;
    private boolean selected;

    PanelButton(int x, int y, int width, int height, String label, Style style, ItemStack icon, OnPress press) {
        super(x, y, width, height, Component.literal(label), press, DEFAULT_NARRATION);
        this.style = style;
        this.icon = icon;
        this.label = label;
    }

    void select(boolean value) {
        selected = value;
        if (style == Style.SWITCH) setMessage(Component.literal(label + (value ? " 开" : " 关")));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        var font = Minecraft.getInstance().font;
        int x = getX();
        int y = getY();
        int right = x + width;
        int bottom = y + height;
        int middle = y + height / 2;
        boolean hover = active && isHoveredOrFocused();
        boolean primary = style == Style.ACTION;
        int fill = primary ? ACCENT : 0xFF26303D;
        if (!active) fill = 0xFF1D242E;
        else if (hover) fill = primary ? 0xFF99F5DA : 0xFF38485A;
        if (style == Style.TAB && selected) fill = 0xFF203A39;
        g.fill(x, y, right, bottom, fill);
        if (hover) g.outline(x, y, width, height, TEXT);
        if (style == Style.TAB && selected) g.fill(x, bottom - 2, right, bottom, ACCENT);

        if (style == Style.SWITCH) {
            int offset = 7;
            if (!icon.isEmpty()) {
                g.item(icon, x + 6, middle - 8);
                offset = 28;
            }
            g.text(font, label, x + offset, middle - 4, active ? TEXT : MUTED, false);
            int knob = selected ? right - 17 : right - 26;
            g.fill(right - 28, middle - 5, right - 8, middle + 5, selected && active ? ACCENT : 0xFF536170);
            g.fill(knob, middle - 3, knob + 7, middle + 3, selected && active ? 0xFF123B34 : TEXT);
        } else {
            int color = primary ? 0xFF102923 : TEXT;
            if (selected) color = ACCENT;
            if (!active) color = 0xFF8793A0;
            String text = font.plainSubstrByWidth(getMessage().getString(), width - 6);
            g.text(font, text, x + (width - font.width(text)) / 2, middle - 4, color, false);
        }
    }
}
