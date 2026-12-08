package local.zeke.actualizador.cliente;

import java.util.List;
import local.zeke.actualizador.Actualizador;
import local.zeke.actualizador.ZekeActualizador;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class PantallaActualizar extends Screen {
   private final Screen anterior;
   private final Actualizador act;
   private Button seguir;
   private Button volver;
   private String error = "";

   PantallaActualizar(Screen anterior, Actualizador act) {
      super(Component.literal("Actualizar el pack"));
      this.anterior = anterior;
      this.act = act;
   }

   @Override
   protected void init() {
      seguir = addRenderableWidget(Button.builder(Component.empty(), b -> pulsar()).bounds(width / 2 - 154, height - 28, 150, 20).build());
      volver = addRenderableWidget(Button.builder(Component.literal("Ahora no"), b -> onClose()).bounds(width / 2 + 4, height - 28, 150, 20).build());
      tick();
   }

   @Override
   public void tick() {
      Actualizador.Estado e = act.estado();
      seguir.setMessage(Component.literal(switch (e) {
         case PREPARADO -> "Cerrar y actualizar";
         case DESCARGANDO -> "Descargando…";
         case ERROR -> "Reintentar";
         default -> "Descargar";
      }));
      seguir.active = e == Actualizador.Estado.PREPARADO || e == Actualizador.Estado.DISPONIBLE || e == Actualizador.Estado.ERROR;
   }

   private void pulsar() {
      if (act.estado() != Actualizador.Estado.PREPARADO) {
         act.descargar();
         return;
      }

      try {
         act.lanzarAplicador(ZekeActualizador.miJar(), true);
         Minecraft.getInstance().stop();
      } catch (Exception x) {
         Actualizador.LOG.error("No se ha podido lanzar el aplicador", x);
         error = "No se ha podido empezar: " + x.getMessage();
      }
   }

   @Override
   public void onClose() {
      Minecraft.getInstance().gui.setScreen(anterior);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float parcial) {
      super.extractRenderState(g, x, y, parcial);
      int medio = width / 2;
      g.centeredText(font, "Pack " + act.manifiesto().version + " · " + mb(act.plan().bytes()) + " MB", medio, 14, 0xFFFFFFFF);
      int fila = 32;

      for (String l : act.manifiesto().novedades.lines().limit(5).toList()) {
         g.centeredText(font, l, medio, fila, 0xFFFFDD66);
         fila += 11;
      }

      fila += 5;
      List<String> cambios = act.plan().resumen;
      int caben = Math.max(1, (height - 62 - fila) / 11);

      for (int i = 0; i < Math.min(caben, cambios.size()); i++) {
         boolean resto = i == caben - 1 && cambios.size() > caben;
         g.centeredText(font, resto ? "… y " + (cambios.size() - i) + " más" : cambios.get(i), medio, fila, 0xFFCCCCCC);
         fila += 11;
      }

      String abajo = !error.isEmpty() ? error : switch (act.estado()) {
         case DESCARGANDO -> mb(act.bajado.get()) + " de " + mb(act.plan().bytes()) + " MB";
         case PREPARADO -> "Listo. El juego se cerrará; espera al aviso y vuelve a abrirlo.";
         case OTRO_NEOFORGE -> "Esta versión necesita NeoForge " + act.manifiesto().neoforge + ": instálalo a mano.";
         case ERROR -> act.error();
         default -> "";
      };
      g.centeredText(font, abajo, medio, height - 48, 0xFFFFFFFF);
      if (act.estado() == Actualizador.Estado.DESCARGANDO) {
         int ancho = (int)(200 * act.bajado.get() / Math.max(1L, act.plan().bytes()));
         g.fill(medio - 100, height - 36, medio + 100, height - 33, 0xFF444444);
         g.fill(medio - 100, height - 36, medio - 100 + ancho, height - 33, 0xFF55DD55);
      }
   }

   private static String mb(long b) {
      return String.format("%.1f", b / 1048576.0);
   }
}
