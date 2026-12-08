package local.zeke.actualizador;

import java.nio.file.Path;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Servidor dedicado: /zekepack. Los cambios se aplican al pararlo. */
@Mod(value = "zekeactualizador", dist = Dist.DEDICATED_SERVER)
public final class ZekeActualizador {
   private final Actualizador act = crear("servidor");
   private volatile MinecraftServer servidor;

   public ZekeActualizador() {
      act.alCambiar(this::avisar);
      NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
         servidor = e.getServer();
         act.buscar();
      });
      NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> alParar());
      NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, this::comandos);
      NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
         if (act.estado() == Actualizador.Estado.DISPONIBLE && e.getEntity() instanceof ServerPlayer j && j.createCommandSourceStack().permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_ADMIN)) {
            j.sendSystemMessage(texto());
         }
      });
   }

   public static Actualizador crear(String lado) {
      Path juego = FMLPaths.GAMEDIR.get();
      String neo = ModList.get().getModContainerById("neoforge").orElseThrow().getModInfo().getVersion().toString();
      return new Actualizador(juego, lado, neo, Actualizador.direccion(juego));
   }

   public static Path miJar() {
      return ModList.get().getModFileById("zekeactualizador").getFile().getFilePath();
   }

   private Component texto() {
      String t = switch (act.estado()) {
         case APAGADO -> "El actualizador no tiene dirección configurada.";
         case BUSCANDO -> "Buscando actualizaciones…";
         case AL_DIA -> "El pack está al día (" + act.manifiesto().version + ").";
         case DISPONIBLE -> "Hay pack nuevo (" + act.manifiesto().version + "): " + act.plan().resumen.size() + " cambios. Usa /zekepack actualizar\n" + String.join("\n", act.plan().resumen);
         case OTRO_NEOFORGE -> "El pack nuevo necesita NeoForge " + act.manifiesto().neoforge + ": instálalo a mano.";
         case DESCARGANDO -> "Descargando: " + act.bajado.get() / 1048576 + " de " + act.plan().bytes() / 1048576 + " MB.";
         case PREPARADO -> "Actualización descargada: se aplicará al parar el servidor.";
         case ERROR -> act.error();
      };
      return Component.literal("[ZEKE] " + t);
   }

   private void avisar() {
      MinecraftServer s = servidor;
      Component c = texto();
      Actualizador.LOG.info(c.getString());
      if (s != null && act.estado() == Actualizador.Estado.PREPARADO) {
         s.execute(() -> s.getPlayerList().getPlayers().stream().filter(j -> j.createCommandSourceStack().permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_ADMIN)).forEach(j -> j.sendSystemMessage(c)));
      }
   }

   private void comandos(RegisterCommandsEvent e) {
      e.getDispatcher().register(Commands.literal("zekepack").requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
         .executes(c -> responder(c.getSource()))
         .then(Commands.literal("buscar").executes(c -> {
            act.buscar();
            return responder(c.getSource());
         }))
         .then(Commands.literal("actualizar").executes(c -> {
            act.descargar();
            return responder(c.getSource());
         })));
   }

   private int responder(CommandSourceStack s) {
      s.sendSuccess(this::texto, false);
      return 1;
   }

   private void alParar() {
      if (act.estado() != Actualizador.Estado.PREPARADO) {
         return;
      }

      try {
         if (Actualizador.windows()) {
            act.lanzarAplicador(miJar(), false);
         } else {
            act.aplicarAqui();
            Actualizador.LOG.info("Pack actualizado a {}. Los archivos anteriores están en {}/copia", act.manifiesto().version, Aplicador.CARPETA);
         }
      } catch (Exception x) {
         Actualizador.LOG.error("No se ha podido aplicar la actualización; todo sigue como estaba", x);
      }
   }
}
