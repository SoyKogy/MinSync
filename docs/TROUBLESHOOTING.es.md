# Solución de problemas e instalación de MinSync

[English](TROUBLESHOOTING.md) - [Volver al README](../README.es.md)

Busca el aviso que ves en [problemas de sincronización](#si-se-detiene-la-sincronización). Si aún no tienes MinSync, ve directamente a [instalar el mod](#instalar-el-mod-en-ambos-dispositivos).

## Si se detiene la sincronización

| Estado | Qué hacer |
| --- | --- |
| Paquete incompleto o error de integridad | Espera a Syncthing en ambos equipos. Comprueba la importación desde los ajustes y reinicia por completo cuando esté lista. |
| Syncthing indica un error de `chmod` en Android | Activa **Ignorar permisos** para esa carpeta en Syncthing y espera a que indique **Al día**. |
| Versión incompatible | Compara las versiones del juego y del mod en ambos equipos, incluida la versión que creó el paquete pendiente. Actualizar el juego no convierte un paquete anterior. |
| Error de permisos, respaldo o espacio | Vuelve a seleccionar las carpetas originales, concede acceso de escritura o libera espacio. Comprueba la importación antes de continuar. |
| Falta un respaldo de una elección | Si aparece **Volver a comparar**, la elección sigue pendiente. Puedes descartarla, revisar ambas campañas y confirmar de nuevo para crear respaldos válidos. |
| Archivo en conflicto de Syncthing o identidad inesperada | Conserva la carpeta compartida y las dos campañas. Resuelve el problema de almacenamiento o identidad antes de reintentar. Solo se ofrecen para comparar copias verificadas. |

## Instalar el mod en ambos dispositivos

**MinSync 0.3.0-beta.5 - Versión objetivo del juego 159.7.** Instala la misma versión del juego, el mismo JAR del mod y los mismos mods de contenido en ambos equipos. Exporta una copia independiente de cada campaña antes de vincularlos.

**Descarga la compilación de main desde GitHub Actions.** Inicia sesión en GitHub y abre la última compilación correcta de un envío a `main`. En **Artifacts**, descarga `MinSync-<commit>` y extrae `MinSync-0.3.0-beta.5.jar` del ZIP. [Abrir las compilaciones](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain+event%3Apush)

1. En cada dispositivo, abre **Ajustes > Datos del juego > Exportar datos** en Mindustry.
2. Instala el mismo JAR en ambos desde **Mods > Importar mod** y reinicia Mindustry por completo.

En la beta.5, abre **Ajustes > MinSync > Guía desde cero** en ambos equipos. La guía recuerda el paso en cada uno. Si ya tienes la carpeta compartida, **Ya comparto una carpeta** abre el selector directamente.

## Configurar la sincronización manualmente

Si ya usas Syncthing, conserva tu instalación. Si es tu primera vez, instala la aplicación en los dos dispositivos. [Instalador para Windows](https://github.com/Bill-Stewart/SyncthingWindowsSetup/releases/latest) - [Syncthing-Fork para Android](https://github.com/researchxxl/syncthing-android/releases/latest)

1. Si ya compartes una carpeta entre los dos dispositivos con Syncthing, úsala. Si empiezas de cero, vincula los dispositivos en Syncthing, comparte una carpeta desde cualquiera y acepta la invitación en el otro. Puedes elegir dónde guardarla en cada dispositivo. Espera a que indique **Actualizado** en Windows y **Sincronizado** en Android. [Guía de Syncthing](https://docs.syncthing.net/intro/getting-started.html#configuring)
2. En cada dispositivo, abre **Ajustes > MinSync > Ya comparto una carpeta** y selecciona la carpeta compartida. En Android pulsa **Usar esta carpeta** y concede el acceso para que siga disponible al reiniciar. Si el selector solo muestra "Recientes", abre su menú y elige **Mostrar almacenamiento interno** cuando esté disponible. MinSync crea su subcarpeta y guarda los respaldos en el dispositivo. Al actualizar una instalación vinculada, conserva la carpeta y las opciones que ya tengas.
3. En el dispositivo de origen, usa **Guardar y salir** dentro del sector. Cuando la partida esté lista para sincronizar, puedes cerrar Mindustry. Deja ambos equipos conectados y abre el juego en el otro. Si ya estaba abierto, ciérralo y vuelve a abrirlo. Comprueba el sector antes de continuar. En beta.5, **Carpeta vinculada aquí** indica que se configuró ese equipo. **Primera partida recibida** aparece cuando el receptor ya comprobó una campaña. Si los dos tenían progreso, se abre **Comparar campañas** en el menú. Puedes elegir **Decidir después** y volver desde Ajustes. En **Opciones de sincronización** puedes cambiar la apertura automática por un aviso.
