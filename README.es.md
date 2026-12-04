# MinSync

[English](README.md)

Juega tu campaña de Mindustry en Windows o Android y llévala al otro dispositivo con Syncthing. Desde cualquiera puedes empezar la campaña, conservar tu progreso o elegir la otra copia.

**MinSync 0.3.0-beta.4 · Versión objetivo del juego 159.7.** Instala la misma versión del juego, el mismo JAR del mod y los mismos mods de contenido en ambos equipos. Exporta una copia independiente de cada campaña antes de vincularlos.

**Descarga la beta.4 desde GitHub Actions.** Inicia sesión en GitHub y abre la última compilación correcta de un envío a `main`. En **Artifacts**, descarga `MinSync-<commit>` y extrae `MinSync-0.3.0-beta.4.jar` del ZIP. Importa ese JAR en ambos dispositivos. [Abrir las compilaciones](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain+event%3Apush)

## Configuración inicial

Si ya usas Syncthing, conserva tu instalación. Si es tu primera vez, instala la aplicación en los dos dispositivos. [Instalador para Windows](https://github.com/Bill-Stewart/SyncthingWindowsSetup/releases/latest) · [Syncthing-Fork para Android](https://github.com/researchxxl/syncthing-android/releases/latest)

1. En cada dispositivo, abre **Ajustes → Datos del juego → Exportar datos** en Mindustry.
2. Si ya compartes una carpeta entre los dos dispositivos con Syncthing, úsala. Si empiezas de cero, vincula los dispositivos en Syncthing, comparte una carpeta desde cualquiera y acepta la invitación en el otro. Puedes elegir dónde guardarla en cada dispositivo. Espera a que indique **Al día**. [Guía de Syncthing](https://docs.syncthing.net/intro/getting-started.html#configuring)
3. Instala el mismo JAR en ambos desde **Mods → Importar mod** y reinicia Mindustry por completo.
4. En cada dispositivo, abre **Ajustes → MinSync → Vincular carpeta de Syncthing** y selecciona la carpeta compartida. En Android pulsa **Usar esta carpeta** y concede el acceso para que siga disponible al reiniciar. Si el selector solo muestra «Recientes», abre su menú y elige **Mostrar almacenamiento interno** cuando esté disponible. MinSync crea su subcarpeta y guarda los respaldos en el dispositivo. Al actualizar una instalación vinculada, conserva la carpeta y las opciones que ya tengas.
5. En el dispositivo de origen, usa **Guardar y salir** dentro del sector. Tras la publicación puedes cerrar Mindustry. Deja que Syncthing transfiera los archivos y abre Mindustry en el otro equipo desde un arranque en frío. Comprueba el sector antes de continuar. En el candidato beta.5, **Carpeta vinculada aquí** indica que se configuró ese equipo. **Primer guardado recibido** aparece cuando el receptor ya comprobó una campaña. Si los dos tenían progreso, se abre **Comparar campañas** en el menú. Puedes elegir **Decidir después** y volver desde Ajustes. En **Opciones de sincronización** puedes cambiar la apertura automática por un aviso.

## Cambiar de dispositivo

En beta.5, configura **Ajustes → MinSync → Verificar la entrega** en ambos equipos. Elige la carpeta compartida y el otro dispositivo. Con la exportación activada, el receptor puede enviar la confirmación al abrir Mindustry y comprobar el guardado exacto. En **Opciones de sincronización** puedes activar un aviso breve por cada guardado recibido.

**Guarda y cierra → espera a Syncthing → abre el otro dispositivo.** Comprueba **Ajustes → MinSync** antes de entrar en un sector. En Android, cierra el juego por completo al cambiar de dispositivo. Si reanudas una sesión en segundo plano, seguirás con la campaña que estaba cargada en memoria.

## Cuando las dos campañas han cambiado

Cuando MinSync detecte dos campañas distintas, abre **Ajustes → MinSync → Comparar campañas** desde el menú principal. Si acabas de recibir la otra copia, pulsa **Comprobar importación pendiente**. Compara los desbloqueos exclusivos de cada campaña, los sectores que difieren y, cuando estén disponibles, la oleada y el tiempo jugado. El resumen muestra hasta cinco diferencias de cada tipo. Puedes desplegar la lista de cada campaña o elegir en **Opciones de sincronización** que siempre se abra completa.

| Tu elección | Qué ocurre |
| --- | --- |
| **Conservar este dispositivo** | Continúas con la campaña del equipo que tienes a mano. |
| **Usar partida remota** | Continúas con la copia completa que ya entregó Syncthing. |
| **Cancelar** | Cierras la comparación y ambas campañas siguen disponibles. |

Confirma la campaña por su nombre y reinicia por completo **este dispositivo**. Primero se respaldan ambas copias. Puedes jugar sin conexión con la campaña elegida, también desde Android aunque estés lejos del PC. Solo podrás comparar una copia remota cuando haya llegado completa.

Al reconectar, espera a que Syncthing termine, reinicia el otro dispositivo, deja que sincronice su respuesta y reinicia este. El progreso que hiciste en la rama elegida se conserva cuando llega la respuesta correspondiente. Si los dos equipos eligieron ramas opuestas sin conexión o alguna cambió por separado, las campañas quedan disponibles para otra comparación. Puedes revisar tu elección desde cualquiera.

## Si se detiene la sincronización

| Estado | Qué hacer |
| --- | --- |
| Paquete incompleto o error de integridad | Espera a Syncthing en ambos equipos. Comprueba la importación desde los ajustes y reinicia por completo cuando esté lista. |
| Syncthing indica un error de `chmod` en Android | Activa **Ignorar permisos** para esa carpeta en Syncthing y espera a que indique **Al día**. |
| Versión incompatible | Compara las versiones del juego y del mod en ambos equipos, incluida la versión que creó el paquete pendiente. Actualizar el juego no convierte un paquete anterior. |
| Error de permisos, respaldo o espacio | Vuelve a seleccionar las carpetas originales, concede acceso de escritura o libera espacio. Comprueba la importación antes de continuar. |
| Falta un respaldo de una elección | Si aparece **Volver a comparar**, la elección sigue pendiente. Puedes descartarla, revisar ambas campañas y confirmar de nuevo para crear respaldos válidos. |
| Archivo en conflicto de Syncthing o identidad inesperada | Conserva la carpeta compartida y las dos campañas. Resuelve el problema de almacenamiento o identidad antes de reintentar. Solo se ofrecen para comparar copias verificadas. |

## Respaldos y restauración

Abre **Ajustes → MinSync → Respaldos de campaña** y selecciona una copia para exportar su ZIP. La carpeta local guarda hasta **10** ZIP previos a una importación en `AutoSync/`, **5** importaciones fallidas en `FailedImports/` y **5** registros de conflicto en `Conflicts/` con las copias de PC y Android. Para restaurar una campaña, cierra ambos juegos, respalda tu progreso actual, desactiva temporalmente la sincronización automática y usa **Ajustes → Datos del juego → Importar datos** con el ZIP elegido. Para restaurar, usa el ZIP exportado desde beta.4 o posterior. La sincronización queda en pausa. Comprueba tus sectores y vuelve a vincular la carpeta original cuando quieras continuar.

Si pierdes un equipo, puedes exportar las copias que ya estén en el dispositivo disponible aunque el otro siga desconectado. Los respaldos de ambas ramas permanecen en su carpeta después de restaurar una de ellas. Si usabas una carpeta de respaldos personalizada, vuelve a seleccionarla en **Opciones de sincronización** para ver esas copias.

## Compatibilidad y soporte

- Se puede leer un último paquete de 0.2.0, 0.3.0-beta.1, 0.3.0-beta.2 o 0.3.0-beta.3 si coincide la versión del juego. Actualiza ambos dispositivos antes de publicar una respuesta. Las elecciones de campaña usan el protocolo 2.
- Se verificó la ida y vuelta de una campaña entre Windows y un emulador Android con 159.7, y entre Windows y un Galaxy A55 con Android 16 y el juego 160.5. El mod también compila y pasa las pruebas automatizadas con 160.4 y 160.8. El cliente de Windows 160.8 bloqueó correctamente una transferencia de 159.7. Linux y macOS siguen sin probarse. iOS no puede cargar este mod Java.
- Al reportar un fallo indica las versiones del juego y del mod, la plataforma, el estado visible y los últimos pasos. Omite rutas e identificadores privados. Usa [GitHub Issues](https://github.com/SoyKogy/MinSync/issues) o contacta a **@SoyKogy** en Discord.
- Para compilar y verificar el mod, consulta la [guía de contribución](CONTRIBUTING.md), la [lista de pruebas](docs/MANUAL_QA.md) y las [instrucciones de publicación](docs/RELEASING.md).

## Aviso de autoría mediante IA

> Este fork fue ideado, estructurado y dirigido por SoyKogy, mientras que su código y documentación fueron escritos enteramente mediante IA. Pueden existir errores inesperados. Si encuentras cualquier problema, abre un issue en GitHub o contacta a @SoyKogy en Discord.

## Origen, créditos y licencia

Este es un fork independiente de [ascpial/MindustryAutoSync](https://github.com/ascpial/MindustryAutoSync), creado originalmente por **ascpial**. Agradecemos al autor original por el proyecto y sus bases. No se planea enviar un pull request al repositorio original.

El proyecto continúa bajo la **GNU General Public License v3.0**. Consulta [LICENSE](LICENSE). Las versiones modificadas deben conservar los avisos aplicables y ofrecer el código fuente correspondiente bajo GPL-3.0.
