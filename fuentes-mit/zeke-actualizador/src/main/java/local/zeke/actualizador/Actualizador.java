package local.zeke.actualizador;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Busca la versión nueva, la descarga y deja escrito el plan que ejecuta Aplicador. */
public final class Actualizador {
   public enum Estado {
      APAGADO, BUSCANDO, AL_DIA, DISPONIBLE, OTRO_NEOFORGE, DESCARGANDO, PREPARADO, ERROR
   }

   public static final Logger LOG = LoggerFactory.getLogger("ZEKE Actualizador");
   private final Path juego;
   private final String lado;
   private final String neoforge;
   private final String url;
   private final HttpClient http = HttpClient.newBuilder()
      .followRedirects(HttpClient.Redirect.NORMAL)
      .connectTimeout(Duration.ofSeconds(15))
      .build();
   public final AtomicLong bajado = new AtomicLong();
   private volatile Estado estado = Estado.APAGADO;
   private volatile Manifiesto manifiesto;
   private volatile Plan plan;
   private volatile String error = "";
   private volatile Runnable alCambiar = () -> {};

   public Actualizador(Path juego, String lado, String neoforge, String url) {
      this.juego = juego.toAbsolutePath().normalize();
      this.lado = lado;
      this.neoforge = neoforge;
      this.url = url;
   }

   /** La dirección va dentro del jar; config/zekeactualizador.txt permite cambiarla sin recompilar. */
   public static String direccion(Path juego) {
      try {
         Path p = juego.resolve("config/zekeactualizador.txt");
         if (Files.exists(p)) {
            return Files.readString(p).strip();
         }

         try (InputStream in = Actualizador.class.getResourceAsStream("/zekeactualizador.properties")) {
            Properties x = new Properties();
            x.load(in);
            return x.getProperty("manifiesto", "").strip();
         }
      } catch (IOException | RuntimeException e) {
         return "";
      }
   }

   public Estado estado() {
      return estado;
   }

   public Manifiesto manifiesto() {
      return manifiesto;
   }

   public Plan plan() {
      return plan;
   }

   public String error() {
      return error;
   }

   public void alCambiar(Runnable r) {
      alCambiar = r;
   }

   private void poner(Estado e) {
      estado = e;
      alCambiar.run();
   }

   private void fallo(String que, Exception e) {
      LOG.warn("{}: {}", que, e.toString());
      error = que + ": " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
      poner(Estado.ERROR);
   }

   private static void enSegundoPlano(Runnable r) {
      Thread t = new Thread(r, "ZEKE Actualizador");
      t.setDaemon(true);
      t.start();
   }

   public synchronized void buscar() {
      if (!url.isEmpty() && estado != Estado.BUSCANDO && estado != Estado.DESCARGANDO && estado != Estado.PREPARADO) {
         poner(Estado.BUSCANDO);
         enSegundoPlano(this::buscarAhora);
      }
   }

   void buscarAhora() {
      try {
         // Si quedó un plan a medias de otra vez, ya no vale: se calcula de nuevo.
         Files.deleteIfExists(juego.resolve(Aplicador.CARPETA).resolve("plan.txt"));
         HttpResponse<InputStream> r = pedir(Manifiesto.comprobarUrl(url), Duration.ofSeconds(30));
         byte[] json;

         try (InputStream in = r.body()) {
            json = in.readNBytes(4 << 20);
         }

         Manifiesto m = Manifiesto.leer(new String(json, java.nio.charset.StandardCharsets.UTF_8));
         Plan p = Plan.calcular(juego, m, lado);
         manifiesto = m;
         plan = p;
         LOG.info("Pack {}: {}", m.version, p.vacio() ? "al día" : p.resumen.size() + " cambios");
         poner(p.vacio() ? Estado.AL_DIA : m.neoforge.equals(neoforge) ? Estado.DISPONIBLE : Estado.OTRO_NEOFORGE);
      } catch (Exception e) {
         fallo("No se ha podido buscar la actualización", e);
      }
   }

   public synchronized void descargar() {
      if (plan != null && (estado == Estado.DISPONIBLE || estado == Estado.ERROR) && manifiesto.neoforge.equals(neoforge)) {
         bajado.set(0L);
         poner(Estado.DESCARGANDO);
         enSegundoPlano(this::descargarAhora);
      }
   }

   void descargarAhora() {
      try {
         Plan p = plan;
         Path base = juego.resolve(Aplicador.CARPETA);
         Path carpeta = Files.createDirectories(base.resolve("descarga"));
         List<String> lineas = new ArrayList<>();
         p.quitar.forEach(q -> lineas.add("Q " + q));

         for (Plan.Descarga d : p.descargas) {
            Path f = carpeta.resolve(d.sha512().substring(0, 32));
            bajar(d, f);
            Path listo = f;
            if (d.contenido() != null) {
               listo = carpeta.resolve(f.getFileName() + "-carpeta");
               Aplicador.borrar(listo);
               extraer(f, listo);
               if (!Huella.carpeta(listo).equals(d.contenido())) {
                  throw new IOException("el datapack " + d.nombre() + " no coincide con el publicado");
               }
            }

            // Un archivo que ocupe el destino y no esté en el plan (p. ej. otro mod con ese nombre) no se pisa.
            if (Files.exists(juego.resolve(d.destino())) && !p.quitar.contains(d.destino())) {
               throw new IOException("ya existe " + d.destino());
            }

            lineas.add("P " + juego.relativize(listo).toString().replace('\\', '/') + "\t" + d.destino());
         }

         Path tmp = base.resolve("plan.tmp");
         Files.write(tmp, lineas);
         Files.move(tmp, base.resolve("plan.txt"), StandardCopyOption.REPLACE_EXISTING);
         poner(Estado.PREPARADO);
      } catch (Exception e) {
         fallo("No se ha podido descargar", e);
      }
   }

   private void bajar(Plan.Descarga d, Path f) throws IOException, InterruptedException {
      if (Files.exists(f) && Files.size(f) == d.tam() && Huella.archivo(f).equals(d.sha512())) {
         bajado.addAndGet(d.tam());
         return;
      }

      IOException ultimo = null;

      for (int intento = 0; intento < 3; intento++) {
         long antes = bajado.get();

         try {
            HttpResponse<InputStream> r = pedir(Manifiesto.comprobarUrl(d.url()), Duration.ofSeconds(60));
            long total = 0L;

            try (InputStream in = r.body(); OutputStream out = Files.newOutputStream(f)) {
               byte[] b = new byte[1 << 16];

               for (int n; (n = in.read(b)) > 0; ) {
                  total += n;
                  if (total > d.tam()) {
                     break;
                  }

                  out.write(b, 0, n);
                  bajado.addAndGet(n);
               }
            }

            if (total != d.tam() || !Huella.archivo(f).equals(d.sha512())) {
               throw new IOException(d.nombre() + " ha llegado dañado");
            }

            return;
         } catch (IOException e) {
            bajado.set(antes);
            Files.deleteIfExists(f);
            ultimo = e;
         }
      }

      throw ultimo;
   }

   private HttpResponse<InputStream> pedir(URI u, Duration espera) throws IOException, InterruptedException {
      HttpRequest q = HttpRequest.newBuilder(u).timeout(espera).header("User-Agent", "zeke-actualizador").build();
      HttpResponse<InputStream> r = http.send(q, HttpResponse.BodyHandlers.ofInputStream());
      if (r.statusCode() != 200) {
         r.body().close();
         throw new IOException("respuesta " + r.statusCode() + " de " + u.getHost());
      }

      return r;
   }

   private static void extraer(Path zip, Path destino) throws IOException {
      Files.createDirectories(destino);

      try (ZipInputStream z = new ZipInputStream(Files.newInputStream(zip))) {
         for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
            Path p = destino.resolve(e.getName()).normalize();
            if (!p.startsWith(destino)) {
               throw new IOException("ruta no permitida en el zip: " + e.getName());
            }

            if (!e.isDirectory()) {
               Files.createDirectories(p.getParent());
               Files.copy(z, p);
            }
         }
      }
   }

   /** Lanza el Aplicador aparte; espera a que se cierre este proceso. */
   public void lanzarAplicador(Path miJar, boolean aviso) throws IOException {
      Path base = juego.resolve(Aplicador.CARPETA);
      Path copia = base.resolve("aplicador.jar");
      Files.copy(miJar, copia, StandardCopyOption.REPLACE_EXISTING);
      Path bin = Path.of(System.getProperty("java.home"), "bin");
      Path java = bin.resolve("javaw.exe");
      if (!Files.exists(java)) {
         java = bin.resolve(windows() ? "java.exe" : "java");
      }

      new ProcessBuilder(
            java.toString(),
            "-cp",
            copia.toString(),
            "local.zeke.actualizador.Aplicador",
            juego.toString(),
            Long.toString(ProcessHandle.current().pid()),
            aviso ? "aviso" : "-"
         )
         .directory(base.toFile())
         .redirectErrorStream(true)
         .redirectOutput(base.resolve("aplicador.log").toFile())
         .start();
   }

   public void aplicarAqui() throws IOException, InterruptedException {
      Aplicador.aplicar(juego, 5);
   }

   public static boolean windows() {
      return System.getProperty("os.name", "").toLowerCase().contains("win");
   }
}
