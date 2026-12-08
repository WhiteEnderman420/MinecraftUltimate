# Eyes of Ice and Fire 1.1.0-zeke-26.3.2 (LGPL-3.0-only)
Original: https://github.com/lucianowayand/eyes-of-ice-and-fire (commit f8c4089), de LucianoWayand, inspirado en el mod de MKuckert.
Adaptación de ZEKE (2026):
- Paso de Forge a NeoForge 26.3 y al port de Ice and Fire de Vladeezyy.
- El ojo solo busca dragones vivos, salvajes, de fase 4 o 5 y bajo tierra; la búsqueda se hace en el servidor.
- Solo se gasta un ojo por uso y la entidad lanzada es una copia del objeto.

El código Java se ha recuperado descompilando nuestro propio jar, porque no se conservó el proyecto; por eso algunas variables se llaman `var1`, `var2`…
Compilar: Java 25, los dos jars en `libs/` y `./gradlew build`.
