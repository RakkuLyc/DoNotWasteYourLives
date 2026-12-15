package com.donotwasteyourlives;

import com.donotwasteyourlives.item.BeatingHeartItem;
import com.donotwasteyourlives.item.GlorifiedHeartItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DoNotWasteYourLives.MOD_ID);

    public static final DeferredItem<Item> BEATING_HEART = ITEMS.registerItem("beating_heart",
        BeatingHeartItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final DeferredItem<Item> GLORIFIED_HEART = ITEMS.registerItem("glorified_heart",
        GlorifiedHeartItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    private ModItems() {}
}
