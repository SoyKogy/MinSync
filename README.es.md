# MinSync

[English](README.md)

Juega tu campaña de Mindustry en Windows o Android y llévala al otro dispositivo con Syncthing. Desde cualquiera puedes empezar la campaña, conservar tu progreso o elegir la otra copia.

**Beta 0.3.0-beta.2 · Versión objetivo del juego 159.7.** Instala la misma versión del juego, el mismo JAR del mod y los mismos mods de contenido en ambos equipos. Exporta una copia independiente de cada campaña antes de vincularlos.

**Descarga la compilación de prueba** desde la última [ejecución correcta de GitHub Actions](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain). Inicia sesión en GitHub, descarga el artefacto MinSync y extrae el JAR. Las pruebas en Android físico siguen pendientes.

## Configuración inicial

1. En cada dispositivo, abre **Ajustes → Datos del juego → Exportar datos** en Mindustry.
2. Vincula los dispositivos en [Syncthing](https://syncthing.net/). Comparte una carpeta dedicada, por ejemplo `MindustrySync`, y espera a que ambos indiquen **Al día**.
3. Instala el mismo JAR universal desde **Mods → Importar mod** en ambos dispositivos. Reinicia el juego por completo.
4. Abre **Ajustes → MinSync**. Selecciona la propia carpeta compartida. El mod escribe `pc/`, `android/` y la identidad de la carpeta directamente en ella. Si ya tienes una carpeta de protocolo en uso, sigue seleccionando esa misma carpeta.
5. Elige una carpeta local de respaldos, fuera de Syncthing y de los datos del juego. En Android, concede acceso permanente de lectura y escritura. Activa la importación y la exportación automáticas.
6. Guarda y cierra el juego en el dispositivo que tiene la campaña que quieres enviar primero. Espera a Syncthing y abre el otro dispositivo. Si ya tiene una campaña, podrás compararlas antes de continuar.

## Cambiar de dispositivo

**Guarda y cierra → espera a Syncthing → abre el otro dispositivo.** Comprueba **Ajustes → MinSync** antes de entrar en un sector. En Android, cierra el juego por completo al cambiar de dispositivo. Si reanudas una sesión en segundo plano, seguirás con la campaña que estaba cargada en memoria.

## Cuando las dos campañas han cambiado

Desde el menú principal, abre **Ajustes → MinSync → Comprobar importación pendiente → Comparar campañas**. Verás los desbloqueos registrados, cuántos archivos de partida hay en cada copia y cuáles difieren. Cuando el archivo incluye esos datos, puedes comparar la oleada y el tiempo jugado de cada lado. Piensa qué sectores e investigaciones quieres conservar. La fecha y la cantidad de archivos no indican qué rama prefieres.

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
| Versión incompatible | Compara las versiones del juego y del mod en ambos equipos, incluida la versión que creó el paquete pendiente. Actualizar el juego no convierte un paquete anterior. |
| Error de permisos, respaldo o espacio | Vuelve a seleccionar las carpetas originales, concede acceso de escritura o libera espacio. Comprueba la importación antes de continuar. |
| Archivo en conflicto de Syncthing o identidad inesperada | Conserva la carpeta compartida y las dos campañas. Resuelve el problema de almacenamiento o identidad antes de reintentar. Solo se ofrecen para comparar copias verificadas. |

## Respaldos y restauración

La carpeta local guarda hasta **10** ZIP previos a una importación en `AutoSync/`, **5** importaciones fallidas en `FailedImports/` y **5** registros de conflicto en `Conflicts/` con las copias de PC y Android. Para restaurar una campaña, cierra ambos juegos, respalda tu progreso actual, desactiva temporalmente la sincronización automática y usa **Ajustes → Datos del juego → Importar datos** con el ZIP elegido. Comprueba la campaña antes de reactivar la sincronización.

## Compatibilidad y soporte

- Se puede leer un último paquete de 0.2.0 o 0.3.0-beta.1 si coincide la versión del juego. Actualiza ambos dispositivos antes de publicar una respuesta. Las elecciones de campaña usan el protocolo 2.
- El mod también compila y pasa las pruebas automatizadas con 160.4 y 160.8. Las pruebas dentro del juego se hicieron con 159.7. Linux y macOS siguen sin probarse. iOS no puede cargar este mod Java.
- Al reportar un fallo indica las versiones del juego y del mod, la plataforma, el estado visible y los últimos pasos. Omite rutas e identificadores privados. Usa [GitHub Issues](https://github.com/SoyKogy/MinSync/issues) o contacta a **@SoyKogy** en Discord.
- Para compilar y verificar el mod, consulta la [guía de contribución](CONTRIBUTING.md), la [lista de pruebas](docs/MANUAL_QA.md) y las [instrucciones de publicación](docs/RELEASING.md).

## Aviso de autoría mediante IA

> Este fork fue ideado, estructurado y dirigido por SoyKogy, mientras que su código y documentación fueron escritos enteramente mediante IA. Pueden existir errores inesperados. Si encuentras cualquier problema, abre un issue en GitHub o contacta a @SoyKogy en Discord.

## Origen, créditos y licencia

Este es un fork independiente de [ascpial/MindustryAutoSync](https://github.com/ascpial/MindustryAutoSync), creado originalmente por **ascpial**. Agradecemos al autor original por el proyecto y sus bases. No se planea enviar un pull request al repositorio original.

El proyecto continúa bajo la **GNU General Public License v3.0**. Consulta [LICENSE](LICENSE). Las versiones modificadas deben conservar los avisos aplicables y ofrecer el código fuente correspondiente bajo GPL-3.0.
