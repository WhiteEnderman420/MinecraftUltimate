package local.zeke.actualizador.cliente;

import local.zeke.actualizador.Actualizador;
import local.zeke.actualizador.ZekeActualizador;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Botón «Actualizar pack» en el menú principal, solo cuando hay algo nuevo. */
@Mod(value = "zekeactualizador", dist = Dist.CLIENT)
public final class ClienteActualizador {
   private Actualizador act;
   private Button boton;

   public ClienteActualizador() {
      NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, this::alAbrir);
   }

   private void alAbrir(ScreenEvent.Init.Post e) {
      if (e.getScreen() instanceof TitleScreen menu) {
         if (act == null) {
            act = ZekeActualizador.crear("cliente");
            act.alCambiar(() -> Minecraft.getInstance().execute(this::refrescar));
            act.buscar();
         }

         boton = Button.builder(Component.empty(), b -> Minecraft.getInstance().gui.setScreen(new PantallaActualizar(menu, act)))
            .bounds(menu.width / 2 - 100, 6, 200, 20)
            .build();
         refrescar();
         e.addListener(boton);
      }
   }

   private void refrescar() {
      if (boton == null) {
         return;
      }

      boton.visible = act.estado() != Actualizador.Estado.APAGADO
         && act.estado() != Actualizador.Estado.BUSCANDO
         && act.estado() != Actualizador.Estado.AL_DIA
         && act.plan() != null;
      if (boton.visible) {
         int n = act.plan().resumen.size();
         boton.setMessage(Component.literal("§eActualizar pack (" + n + (n == 1 ? " cambio)" : " cambios)")));
      }
   }
}
