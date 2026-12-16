package com.bedrockminer.ui;

import com.bedrockminer.Settings;
import com.bedrockminer.logic.Hotbar;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static com.bedrockminer.ui.PanelButton.*;

abstract class MinerPanel extends Screen {
    final Settings settings = Settings.INSTANCE;
    private final ItemStack frame = icon(Items.END_PORTAL_FRAME);
    private final ItemStack bedrock = icon(Items.BEDROCK);
    private final ItemStack piston = icon(Items.PISTON);
    private final ItemStack lever = icon(Items.LEVER);
    private final Hotbar hotbar;
    private final Screen parent;
    private final boolean keys;
    int left, top, span;

    MinerPanel(Screen parent, boolean keys) {
        super(Component.literal("末地门框与基岩"));
        this.parent = parent;
        this.keys = keys;
        hotbar = minecraft.player == null ? null : new Hotbar(minecraft.player.getInventory());
    }

    private ItemStack icon(Item item) {
        return minecraft.level == null || item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    protected final void init() {
        span = Math.min(326, width - 44);
        left = (width - span) / 2;
        top = (height - 204) / 2;
        toggle(span - 94, 0, 94, "启用模组", null, "关闭后可随时通过设置键重新启用。",
                () -> settings.enabled, value -> settings.enabled = value);

        int half = (span - 4) / 2;
        button(0, 30, half, 21, "作业设置", Style.TAB, b -> {
            if (keys) minecraft.gui.setScreen(new MinerScreen(parent));
        }).select(!keys);
        button(half + 4, 30, half, 21, "快捷键", Style.TAB, b -> {
            if (!keys) minecraft.gui.setScreen(new KeybindScreen(parent));
        }).select(keys);

        addControls();
        button(span - 66, 181, 66, 22, "完成", Style.ACTION, button -> onClose());
    }

    abstract void addControls();
    abstract String hint();

    final PanelButton button(int x, int y, int w, int h, String label, Style style, Button.OnPress press) {
        return addRenderableWidget(new PanelButton(left + x, top + y, w, h, label, style, ItemStack.EMPTY, press));
    }

    final PanelButton toggle(int x, int y, int w, String label, Item item, String hint,
                             BooleanSupplier read, Consumer<Boolean> write) {
        PanelButton control = new PanelButton(left + x, top + y, w, 24, label, Style.SWITCH, icon(item), b -> {
            write.accept(!read.getAsBoolean());
            ((PanelButton) b).select(read.getAsBoolean());
            settings.save();
        });
        control.select(read.getAsBoolean());
        control.setTooltip(Tooltip.create(Component.literal(hint)));
        return addRenderableWidget(control);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!MinerKeys.OPEN.matches(event)) return super.keyPressed(event);
        onClose();
        return true;
    }

    private void supplies(GuiGraphicsExtractor g, ItemStack item, int x, int required, boolean extraSupport) {
        int count = hotbar.count(item.getItem());
        g.item(item, x, top + 153);
        int color = count < required || (extraSupport && count == required) ? 0xFFFFB975 : TEXT;
        String amount = count + " / " + required + (extraSupport ? "–3" : "");
        g.text(font, amount, x + 20, top + 157, color, false);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int right = left + span;
        g.fill(left - 12, top - 10, right + 12, top + 214, 0xFA131923);
        g.outline(left - 12, top - 10, span + 24, 224, 0xFF52606E);
        g.item(frame, left, top + 4);
        g.item(bedrock, left + 18, top + 4);
        g.text(font, title, left + (frame.isEmpty() ? 0 : 42), top + 8, TEXT, false);
        g.fill(left, top + 175, right, top + 176, 0xFF36404D);

        if (hotbar != null) {
            g.text(font, "快捷栏", left, top + 157, MUTED, false);
            supplies(g, piston, left + 36, settings.automatic ? 2 : 1, settings.automatic);
            if (settings.automatic) supplies(g, lever, left + 116, 1, false);
        } else if (!settings.saveFailed) {
            g.text(font, "设置会自动保存", left, top + 157, MUTED, false);
        }
        String total = "累计 " + settings.successes + " 块";
        g.text(font, total, right - font.width(total), top + 157, ACCENT, false);
        String help = settings.saveFailed ? "配置保存失败，请检查目录权限" : hint();
        g.text(font, font.plainSubstrByWidth(help, span - 72), left, top + 188,
                settings.saveFailed ? 0xFFFF978A : MUTED, false);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }
}
