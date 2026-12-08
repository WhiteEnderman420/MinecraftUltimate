package io.github.lucianowayand.eyesoficeandfire;

import io.github.lucianowayand.eyesoficeandfire.registry.EyesOfIceAndFireCreativeTabInit;
import io.github.lucianowayand.eyesoficeandfire.registry.EyesOfIceAndFireItemsInit;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod("eyesoficeandfire")
public class EyesOfIceAndFire {
   public static final String MODID = "eyesoficeandfire";

   public EyesOfIceAndFire(IEventBus var1) {
      EyesOfIceAndFireItemsInit.ITEMS.register(var1);
      EyesOfIceAndFireCreativeTabInit.TABS.register(var1);
   }
}
