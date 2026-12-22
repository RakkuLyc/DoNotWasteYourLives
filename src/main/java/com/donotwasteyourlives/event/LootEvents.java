package com.donotwasteyourlives.event;

import com.donotwasteyourlives.DoNotWasteYourLives;
import com.donotwasteyourlives.LivesConfig;
import com.donotwasteyourlives.ModItems;
import com.mojang.serialization.MapCodec;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Puts the Heart (with a small chance) in structure chests. */
@EventBusSubscriber(modid = DoNotWasteYourLives.MOD_ID)
public final class LootEvents {
    private static final Set<ResourceLocation> STRUCTURE_CHESTS = Set.of(
        chest("abandoned_mineshaft"), chest("ancient_city"), chest("ancient_city_ice_box"),
        chest("bastion_bridge"), chest("bastion_hoglin_stable"), chest("bastion_other"), chest("bastion_treasure"),
        chest("buried_treasure"), chest("desert_pyramid"), chest("end_city_treasure"), chest("igloo_chest"),
        chest("jungle_temple"), chest("nether_bridge"), chest("pillager_outpost"), chest("ruined_portal"),
        chest("shipwreck_treasure"), chest("simple_dungeon"), chest("stronghold_corridor"),
        chest("stronghold_crossing"), chest("stronghold_library"), chest("underwater_ruin_big"),
        chest("woodland_mansion"),
        // only the two tables the vaults use: the _common/_rare/_unique ones are pulled in by these, and adding the
        // Heart to them as well would roll it more than once per vault
        chest("trial_chambers/reward"), chest("trial_chambers/reward_ominous"));

    private LootEvents() {}

    public static final DeferredRegister<LootItemConditionType> CONDITIONS =
        DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, DoNotWasteYourLives.MOD_ID);
    private static final Supplier<LootItemConditionType> HEART_CHANCE =
        CONDITIONS.register("heart_chance", () -> new LootItemConditionType(MapCodec.unit(HeartChance.INSTANCE)));

    private enum HeartChance implements LootItemCondition {
        INSTANCE;

        @Override
        public LootItemConditionType getType() {
            return HEART_CHANCE.get();
        }

        @Override
        public boolean test(LootContext context) {
            return context.getRandom().nextFloat() < LivesConfig.heartChestChance();
        }
    }

    private static ResourceLocation chest(String path) {
        return ResourceLocation.withDefaultNamespace("chests/" + path);
    }

    @SubscribeEvent
    public static void onLootTableLoad(LootTableLoadEvent event) {
        if (!STRUCTURE_CHESTS.contains(event.getName())) {
            return;
        }
        event.getTable().addPool(LootPool.lootPool()
            .setRolls(ConstantValue.exactly(1))
            .when(() -> HeartChance.INSTANCE)
            .add(LootItem.lootTableItem(ModItems.BEATING_HEART.get()))
            .build());
    }
}
