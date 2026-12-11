package io.github.seraphina.nyx.mod.item;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;

public final class NyxSwordItem extends SwordItem {
    public NyxSwordItem() {
        super(Tiers.NETHERITE, Integer.MAX_VALUE, -2.4F, new Properties().stacksTo(1).fireResistant().setNoRepair());
    }
}
