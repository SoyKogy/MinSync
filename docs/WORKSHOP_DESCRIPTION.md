# Workshop description — full

> Workshop draft. Publication requires separate approval.

## English

**MinSync — safe PC ↔ Android handoff through Syncthing**

Synchronize Mindustry campaign progress between Windows and Android with one universal JAR. This independent fork uses a sequential PC → Android → PC workflow, validates every package by size and SHA-256, detects simultaneous changes and Syncthing conflict files, and creates a verified local backup before every import.

**Compatibility**

- Targeted and automatically tested with Mindustry 159.7.
- Mindustry 160.4 compiles and passes automated tests, but real in-game QA remains pending.
- Windows and Android are the primary platforms. Both devices must use the same exact Mindustry and mod versions.
- iOS is unsupported. Linux and macOS are not currently tested or promised.

**Setup**

Install Syncthing on both devices, pair them, and share one ordinary folder such as `Documents/MindustrySync` or `Internal storage/MindustrySync`. In the mod, select that shared folder itself; the mod writes its PC and Android packages directly inside it. Separately choose a local, non-synchronized backup folder such as `Documents/MindustryAutoSyncBackups` or `Internal storage/MindustryAutoSyncBackups`. Never select a drive/storage root, Mindustry's internal data directory, overlapping folders, or a synchronized backup folder.

Install the same JAR through Mindustry's mod manager on both devices and enable import/export. The platform automatically uses the PC or Android producer role. Grant permanent Android folder access.

**Use**

1. Use only one device at a time and keep the receiver fully closed.
2. Save and close the sender normally.
3. Wait until Syncthing reports **Up to Date / Al día** on both devices.
4. Start the receiver from a fully stopped process. Import occurs only at this safe cold-start boundary.
5. Check **Settings → MinSync** for the applied status before playing.

If a package is incomplete or cannot be imported, it remains pending. The settings page explains the error and provides **Recheck pending import**. A successful recheck does not modify live saves; fully restart Mindustry to apply safely. There are no endless retries and no silent conflict winner.

Either device can compare two verified campaigns, keep its own or use the last received copy, then play offline after a full restart. Opposing offline choices require another comparison. Both branches are backed up in `Conflicts/` (up to five records).

The mod keeps the newest 10 verified pre-import backups and 5 failed-import diagnostic packages in the chosen local backup folder. Restore a pre-import ZIP with Mindustry's **Settings → Game Data → Import Data** after fully closing both devices.

**Important limitations**

- Never play on both devices at the same time.
- Never open the receiver before Syncthing is Up to Date.
- Android resume, hot mod reload, or installing/updating the mod in an already running session is not a safe import boundary; fully close and reopen.
- Mods are not synchronized. Install matching content mods separately.
- Keep independent Mindustry exports for irreplaceable progress.

This fork addresses user-visible failures including sector progress reverting after synchronization, exports occurring while disabled, missing installable artifacts, partial transfers, simultaneous changes silently overwriting progress, clock differences choosing the winner, interrupted imports without recovery, and errors without a clear retry path.

Forked from [ascpial/MindustryAutoSync](https://github.com/ascpial/MindustryAutoSync), originally created by ascpial, and distributed under GPL-3.0. Thank you to the original author.

> This fork was conceived, structured, and directed by SoyKogy, while its code and documentation were written entirely by AI. Unexpected bugs may exist. If you encounter any problem, please open a GitHub issue or contact @SoyKogy on Discord.

Issues: [GitHub Issues](https://github.com/SoyKogy/MinSync/issues)
Discord: `@SoyKogy`

## Español

**MinSync — entrega segura PC ↔ Android mediante Syncthing**

Sincroniza el progreso de campaña de Mindustry entre Windows y Android con un único JAR universal. Este fork independiente usa un flujo secuencial PC → Android → PC, valida cada paquete por tamaño y SHA-256, detecta cambios simultáneos y conflictos de Syncthing, y crea un respaldo local verificado antes de cada importación.

**Compatibilidad**

- Objetivo y pruebas automatizadas con Mindustry 159.7.
- Mindustry 160.4 compila y pasa las pruebas automatizadas, pero todavía falta QA real dentro del juego.
- Windows y Android son las plataformas principales. Ambos dispositivos deben usar exactamente las mismas versiones de Mindustry y del mod.
- iOS no es compatible. Linux y macOS no están probados ni se prometen actualmente.

**Configuración**

Instala Syncthing en ambos dispositivos, vincúlalos y comparte una carpeta normal como `Documentos/MindustrySync` o `Almacenamiento interno/MindustrySync`. Selecciona esa carpeta compartida en el mod; el mod escribe dentro los paquetes de PC y Android. Elige por separado una carpeta local no sincronizada como `Documentos/MindustryAutoSyncBackups` o `Almacenamiento interno/MindustryAutoSyncBackups`. Nunca selecciones la raíz del almacenamiento, los datos internos de Mindustry, carpetas solapadas ni una carpeta de respaldos sincronizada.

Instala el mismo JAR desde el administrador de mods en ambos dispositivos y activa importación/exportación. La plataforma usa automáticamente el rol productor PC o Android. Conserva los permisos permanentes de Android.

**Uso**

1. Usa solamente un dispositivo a la vez y mantén el receptor totalmente cerrado.
2. Guarda y cierra normalmente el emisor.
3. Espera a que Syncthing indique **Al día / Up to Date** en ambos dispositivos.
4. Abre el receptor desde un proceso completamente detenido. La importación solo ocurre en este arranque en frío seguro.
5. Comprueba **Ajustes → MinSync** antes de jugar.

Si un paquete está incompleto o no puede importarse, permanece pendiente. Los ajustes explican el error y ofrecen **Comprobar importación pendiente**. Una revisión correcta no modifica partidas activas: reinicia completamente Mindustry para aplicar de forma segura. No hay reintentos infinitos ni elección silenciosa en conflictos.

Desde cualquiera de los dos dispositivos puedes comparar las campañas, conservar la propia o usar la última copia recibida y jugar sin conexión tras reiniciar. Si las elecciones se oponen, se vuelven a comparar. Ambas ramas quedan respaldadas en `Conflicts/` (hasta cinco registros).

El mod conserva los 10 respaldos verificados previos más recientes y 5 paquetes fallidos de diagnóstico en la carpeta local elegida. Restaura un ZIP previo con **Ajustes → Datos del juego → Importar datos**, después de cerrar ambos dispositivos.

**Limitaciones importantes**

- Nunca juegues en ambos dispositivos simultáneamente.
- Nunca abras el receptor antes de que Syncthing esté Al día.
- Reanudar Android, recargar el mod o instalarlo/actualizarlo dentro de una sesión ya abierta no es un punto seguro; cierra y vuelve a abrir por completo.
- Los mods no se sincronizan. Instala por separado los mismos mods de contenido.
- Conserva exportaciones independientes de Mindustry para progreso irremplazable.

Este fork busca corregir fallos visibles como progreso de sectores que se revierte después de sincronizar; exportaciones ejecutadas cuando estaban desactivadas; artefactos instalables ausentes; transferencias parciales; cambios simultáneos que sobrescriben progreso; diferencias de reloj eligiendo un ganador; importaciones interrumpidas sin recuperación; y errores sin una forma clara de reintentar.

Fork de [ascpial/MindustryAutoSync](https://github.com/ascpial/MindustryAutoSync), creado originalmente por ascpial y distribuido bajo GPL-3.0. Gracias al autor original.

> Este fork fue ideado, estructurado y dirigido por SoyKogy, mientras que su código y documentación fueron escritos enteramente mediante IA. Pueden existir errores inesperados. Si encuentras cualquier problema, abre un issue en GitHub o contacta a @SoyKogy en Discord.

Issues: [GitHub Issues](https://github.com/SoyKogy/MinSync/issues)
Discord: `@SoyKogy`

# Workshop description — short

## English

Safe sequential Mindustry progress handoff between Windows and Android through Syncthing. One universal JAR, verified size/SHA-256, conflict detection, mandatory pre-import backups, transactional recovery, and a clear pending-package recheck. Use one device at a time, wait for Syncthing to be Up to Date, and fully restart the receiver before importing. Target: Mindustry 159.7; newer-version runtime QA is pending. GPL-3.0 fork of ascpial/MindustryAutoSync.

This fork was conceived, structured, and directed by SoyKogy, while its code and documentation were written entirely by AI. Unexpected bugs may exist. Report problems at [GitHub Issues](https://github.com/SoyKogy/MinSync/issues) or contact `@SoyKogy` on Discord.

## Español

Entrega secuencial y segura del progreso de Mindustry entre Windows y Android mediante Syncthing. Un JAR universal, tamaño/SHA-256 verificados, detección de conflictos, respaldos obligatorios antes de importar, recuperación transaccional y revisión clara del paquete pendiente. Usa un solo dispositivo, espera a que Syncthing esté Al día y reinicia completamente el receptor. Objetivo: Mindustry 159.7; falta QA real en versiones posteriores. Fork GPL-3.0 de ascpial/MindustryAutoSync.

Este fork fue ideado, estructurado y dirigido por SoyKogy, mientras que su código y documentación fueron escritos enteramente mediante IA. Pueden existir errores inesperados. Reporta problemas en [GitHub Issues](https://github.com/SoyKogy/MinSync/issues) o contacta a `@SoyKogy` en Discord.
