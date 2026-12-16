package com.bedrockminer.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.Items;

public final class MinerScreen extends MinerPanel {
    private PanelButton batch;

    public MinerScreen(Screen parent) {
        super(parent, false);
    }

    @Override
    void addControls() {
        int w = (span - 6) / 2;
        int x = w + 6;
        toggle(0, 60, w, "自动搭建", Items.PISTON, "通常需要 2 个活塞。拉杆无处附着时，用第 3 个活塞临时垫底。关闭后请手动搭建并供电。",
                () -> settings.automatic, value -> {
                    settings.automatic = value;
                    batch.active = value;
                });
        batch = toggle(x, 60, w, "批量模式", Items.CHEST, "门框与基岩可混合点选。最多同时选 8 块，重复目标自动忽略。",
                () -> settings.batch, value -> settings.batch = value);
        batch.active = settings.automatic;

        toggle(0, 90, w, "自动切换工具", Items.DIAMOND_PICKAXE, "挖掘时选取快捷栏里速度最快的工具，计入效率附魔。",
                () -> settings.switchTool, value -> settings.switchTool = value);
        toggle(x, 90, w, "自动清理", Items.HOPPER, "破除成功后依次挖掉拉杆、工作活塞及本次搭建的临时支撑。",
                () -> settings.cleanup, value -> settings.cleanup = value);
        toggle(0, 120, w, "目标高亮", Items.SPYGLASS, "青色为当前目标，金色为等待中的目标。",
                () -> settings.highlight, value -> settings.highlight = value);
        toggle(x, 120, w, "显示进度", Items.CLOCK, "在左上角显示步骤、目标坐标、队列和累计成功次数。",
                () -> settings.showProgress, value -> settings.showProgress = value);
    }

    @Override
    String hint() {
        if (!settings.enabled) return "模组已关闭，点击右上角启用";
        if (!settings.automatic) return "左键点击已伸出的活塞底座，潜行取消";
        if (!MinerKeys.MINE.isUnbound()) {
            return "瞄准门框或基岩按 " + MinerKeys.MINE.getTranslatedKeyMessage().getString() + "，潜行取消";
        }
        return settings.batch ? "手持活塞左键点选，潜行取消整队" : "手持活塞左键点击门框或基岩，潜行取消";
    }
}
