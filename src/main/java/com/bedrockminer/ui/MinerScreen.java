package com.bedrockminer.ui;

import com.bedrockminer.Settings;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class MinerScreen extends Screen {
    public static final KeyMapping OPEN = new KeyMapping("key.bedrockminer.open", InputConstants.KEY_B,
            KeyMapping.Category.MISC);
    private static final int WIDTH = 280;
    private static final int COLUMN = 137;
    private final Settings settings = Settings.INSTANCE;
    private final ItemStack icon = minecraft.level == null ? ItemStack.EMPTY : new ItemStack(Items.BEDROCK);
    private int left, top;
    private boolean listening;
    private Button binding;
    private Button batch;

    public MinerScreen() {
        super(Component.literal("破基岩设置"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - 178) / 2;
        toggle(0, 30, WIDTH, "模组总开关", "关闭后暂停所有破基岩操作，仍可打开设置。",
                () -> settings.enabled, value -> settings.enabled = value);
        toggle(0, 56, COLUMN, "自动破基岩", "关闭后，手动放好朝上的活塞并用旁边的拉杆供电，再左键点击活塞。",
                () -> settings.automatic, value -> {
                    settings.automatic = value;
                    batch.active = value;
                });
        toggle(143, 56, COLUMN, "自动切换工具", "挖掘时使用快捷栏里挖掘速度最快的工具。",
                () -> settings.switchTool, value -> settings.switchTool = value);
        toggle(0, 80, COLUMN, "自动清理", "成功后挖掉本次使用的拉杆和反向活塞。",
                () -> settings.cleanup, value -> settings.cleanup = value);
        batch = toggle(143, 80, COLUMN, "批量模式", "自动模式下，工作时可继续左键点选基岩，最多同时选中 8 块。潜行取消全部。",
                () -> settings.batch, value -> settings.batch = value);
        batch.active = settings.automatic;
        toggle(0, 104, COLUMN, "目标高亮", "青色标记当前目标，金色标记排队中的基岩。",
                () -> settings.highlight, value -> settings.highlight = value);
        toggle(143, 104, COLUMN, "显示进度", "工作时在左上角显示当前步骤、等待数量和累计成功次数。",
                () -> settings.showProgress, value -> settings.showProgress = value);

        binding = addRenderableWidget(Button.builder(keyLabel(), button -> {
            listening = !listening;
            button.setMessage(keyLabel());
        }).bounds(left, top + 156, COLUMN, 20).build());
        addRenderableWidget(Button.builder(Component.literal("完成"), button -> onClose())
                .bounds(left + 143, top + 156, COLUMN, 20).build());
    }

    private Button toggle(int x, int y, int width, String name, String hint,
                          BooleanSupplier read, Consumer<Boolean> write) {
        return addRenderableWidget(Button.builder(label(name, read.getAsBoolean()), button -> {
            write.accept(!read.getAsBoolean());
            button.setMessage(label(name, read.getAsBoolean()));
            settings.save();
        }).bounds(left + x, top + y, width, 20).tooltip(Tooltip.create(Component.literal(hint))).build());
    }

    private Component label(String name, boolean on) {
        return Component.literal(name + "  ").append(Component.literal(on ? "开" : "关")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }

    private Component keyLabel() {
        if (listening) return Component.literal("请按下新按键").withStyle(ChatFormatting.YELLOW);
        return Component.literal("设置快捷键  ").append(OPEN.getTranslatedKeyMessage());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (listening) {
            if (!event.isEscape()) {
                OPEN.setKey(InputConstants.getKey(event));
                KeyMapping.resetMapping();
                minecraft.options.save();
            }
            listening = false;
            binding.setMessage(keyLabel());
            return true;
        }
        if (OPEN.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private String hint() {
        if (settings.saveFailed) return "保存失败，请检查配置目录权限";
        if (listening) return "按 Esc 取消修改";
        if (!settings.enabled) return "模组已关闭";
        if (!settings.automatic) return "左键点击已通电的朝上活塞，潜行取消";
        return settings.batch ? "手持活塞开始，左键追加目标，潜行取消" : "手持普通活塞左键点击基岩，潜行取消";
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left - 10, top - 10, left + WIDTH + 10, top + 188, 0xDB16161A);
        graphics.outline(left - 10, top - 10, WIDTH + 20, 198, 0xFF646469);
        graphics.item(icon, left, top + 2);
        graphics.text(font, title, left + 21, top + 6, 0xFFFFFFFF);
        String count = "累计成功 " + settings.successes + " 次";
        graphics.text(font, count, left + WIDTH - font.width(count), top + 6, 0xFF9EF0C2);
        graphics.fill(left, top + 22, left + WIDTH, top + 23, 0xFF515156);
        graphics.centeredText(font, hint(), width / 2, top + 134, settings.saveFailed ? 0xFFFF8080 : 0xFFD0D0D0);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }
}
