package com.loucoscraft.menu;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Classe principal do mod. O Forge encontra ela pela anotação @Mod.
 * O MODID precisa ser igual ao mod_id do gradle.properties.
 */
@Mod(LoucosCraftMenu.MODID)
public class LoucosCraftMenu {

    public static final String MODID = "loucoscraft_menu";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LoucosCraftMenu() {
        LOGGER.info("Loucos_Craft Menu carregado!");
    }
}
