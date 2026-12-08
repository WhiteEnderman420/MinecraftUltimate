package io.github.lucianowayand.eyesoficeandfire.registry;

import com.github.alexthe666.iceandfire.entity.DragonType;
import io.github.lucianowayand.eyesoficeandfire.EnderEyes;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class EyesOfIceAndFireItemsInit {
   public static final Items ITEMS = DeferredRegister.createItems("eyesoficeandfire");
   public static final DeferredItem<EnderEyes> EYE_OF_FIRE_DRAGON = ITEMS.registerItem(
      "eye_of_fire_dragon", var0 -> new EnderEyes(var0.stacksTo(16), DragonType.FIRE)
   );
   public static final DeferredItem<EnderEyes> EYE_OF_ICE_DRAGON = ITEMS.registerItem(
      "eye_of_ice_dragon", var0 -> new EnderEyes(var0.stacksTo(16), DragonType.ICE)
   );
   public static final DeferredItem<EnderEyes> EYE_OF_LIGHTNING_DRAGON = ITEMS.registerItem(
      "eye_of_lightning_dragon", var0 -> new EnderEyes(var0.stacksTo(16), DragonType.LIGHTNING)
   );
}
