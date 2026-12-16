package com.bedrockminer.ui;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<MinerScreen> getModConfigScreenFactory() {
        return MinerScreen::new;
    }
}
