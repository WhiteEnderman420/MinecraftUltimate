package io.github.lucianowayand.eyesoficeandfire.registry;

import io.github.lucianowayand.eyesoficeandfire.EnderEyes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class EyesOfIceAndFireCreativeTabInit {
   public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "eyesoficeandfire");
   public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EYES_OF_ICE_AND_FIRE_TAB = TABS.register(
      "eyesoficeandfire_tab",
      () -> CreativeModeTab.builder()
         .title(Component.translatable("itemGroup.eyesoficeandfire_tab"))
         .icon(((EnderEyes)EyesOfIceAndFireItemsInit.EYE_OF_FIRE_DRAGON.get())::getDefaultInstance)
         .displayItems((var0, var1) -> {
            var1.accept((ItemLike)EyesOfIceAndFireItemsInit.EYE_OF_FIRE_DRAGON.get());
            var1.accept((ItemLike)EyesOfIceAndFireItemsInit.EYE_OF_ICE_DRAGON.get());
            var1.accept((ItemLike)EyesOfIceAndFireItemsInit.EYE_OF_LIGHTNING_DRAGON.get());
         })
         .build()
   );
}
