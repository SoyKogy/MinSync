# MinSync

[English](README.md)

Juega tu campaña de Mindustry en Windows o Android y llévala al otro dispositivo con Syncthing. Desde cualquiera puedes empezar la campaña, conservar tu progreso o elegir la otra copia.

**MinSync 0.3.0-beta.5 - Versión objetivo del juego 159.7.** Instala la misma versión del juego, el mismo JAR del mod y los mismos mods de contenido en ambos equipos. Exporta una copia independiente de cada campaña antes de vincularlos.

## Configuración inicial

En la beta.5, abre **Ajustes > MinSync > Configurar desde cero** en Mindustry. Puedes seguir los seis pasos desde cualquiera de los dos dispositivos. Si Syncthing ya está instalado, abre la aplicación en ambos y continúa con el paso 2.

### 1. Instalar Syncthing

**En Windows:**

1. Abre el instalador de Syncthing para Windows. Al terminar, abre la interfaz web de Syncthing. [Instalador de Windows](https://github.com/Bill-Stewart/SyncthingWindowsSetup/releases/latest)

**En Android:**

2. Instala y abre Syncthing-Fork. Inicia Syncthing y permite las notificaciones para recibir las invitaciones. [Syncthing-Fork](https://github.com/researchxxl/syncthing-android/releases/latest)

### 2. Conectar los dispositivos

**En Windows:**

1. En la interfaz web, abre Acciones > Mostrar ID. Deja el código QR en pantalla.

**En Android:**

2. En Syncthing-Fork, abre Dispositivos y pulsa +. Escanea el QR del PC o escribe su ID.
3. En Nombre del dispositivo, escribe "Mi PC" y confirma arriba a la derecha.

**En Windows:**

4. En la solicitud que aparece en Syncthing, pulsa Añadir dispositivo. Ponle un nombre reconocible al teléfono y pulsa Guardar. Espera a que aparezca conectado.

### 3. Compartir una carpeta

**En Windows:**

1. Pulsa Añadir carpeta. En General, escribe "MinSync" en Etiqueta de la carpeta.
2. Deja Grupo carpeta vacío y conserva el ID de la carpeta que generó Syncthing.
3. En Ruta de la carpeta, escribe `~/MinSync` si es nueva o está vacía, o elige otra carpeta vacía para los envíos.
4. Abre la pestaña Compartir. Activa la casilla junto al nombre que le diste al teléfono y pulsa Guardar.

**En Android:**

5. En la notificación de Syncthing-Fork que ofrece "MinSync", pulsa Aceptar.
6. En Directorio, crea o elige una carpeta vacía llamada MinSync en Documentos del almacenamiento interno. Pulsa Usar esta carpeta y concede el acceso. De vuelta en Syncthing-Fork, conserva el ID de la invitación y confirma arriba a la derecha.

### 4. Vincular la carpeta en Mindustry

**En Windows:**

1. Pulsa "Elegir esa carpeta" en esta guía, o "Ya comparto una carpeta" desde Ajustes > MinSync. En Ruta de la carpeta, pega la ruta de Syncthing o busca la carpeta. Pulsa Usar esta carpeta y comprueba la ruta junto a la marca de verificación.

**En Android:**

2. Pulsa "Elegir esa carpeta" en esta guía, o "Ya comparto una carpeta" desde Ajustes > MinSync. Abre la carpeta que aceptaste (por ejemplo, Documentos > MinSync), pulsa Usar esta carpeta y concede el acceso.

Continúa cuando veas "Carpeta vinculada aquí" en ambos equipos.

### 5. Enviar el primer guardado

Elige como origen el equipo con la campaña que quieres enviar.

**En Windows:**

1. Si envías desde el PC, abre tu sector y pulsa Guardar y salir en el menú de pausa. Comprueba que MinSync indique que se publicó.

**En Android:**

2. Si envías desde el teléfono, abre tu sector y pulsa Guardar y salir en el menú de pausa. Comprueba que MinSync indique que se publicó.

Deja Syncthing en marcha hasta que la carpeta figure como "Actualizado" en Windows y "Sincronizado" en Android.

### 6. Comprobar la recepción

**En Windows:**

1. Si recibes en el PC, cierra Mindustry y vuelve a abrirlo. En Ajustes > MinSync, busca "Primer guardado recibido".

**En Android:**

2. Si recibes en el teléfono, cierra Mindustry por completo y vuelve a abrirlo. En Ajustes > MinSync, busca "Primer guardado recibido".

Si aparece "Comparar campañas", revisa ambas copias o pulsa "Decidir después". Tras recibir la campaña, abre el sector para comprobar tu progreso.

Si aparece un error o necesitas los pasos manuales para instalar el mod, consulta la [guía de solución de problemas e instalación](docs/TROUBLESHOOTING.es.md).

## Cambiar de dispositivo

En beta.5, configura **Ajustes > MinSync > Configurar confirmación de entrega** en ambos equipos. Elige la carpeta compartida y el otro dispositivo. Con la exportación activada, el receptor puede enviar la confirmación al abrir Mindustry y comprobar el guardado exacto. En **Opciones de sincronización** puedes activar un aviso breve por cada guardado recibido.

**Guarda y cierra > espera a Syncthing > abre el otro dispositivo.** Comprueba **Ajustes > MinSync** antes de entrar en un sector. En Android, cierra el juego por completo al cambiar de dispositivo. Si reanudas una sesión en segundo plano, seguirás con la campaña que estaba cargada en memoria.

## Cuando las dos campañas han cambiado

Cuando MinSync detecte dos campañas distintas, abre **Ajustes > MinSync > Comparar campañas** desde el menú principal. Si acabas de recibir la otra copia, pulsa **Comprobar importación pendiente**. Compara los desbloqueos exclusivos de cada campaña, los sectores que difieren y, cuando estén disponibles, la oleada y el tiempo jugado. El resumen muestra hasta cinco diferencias de cada tipo. Puedes desplegar la lista de cada campaña o elegir en **Opciones de sincronización** que siempre se abra completa.

| Tu elección | Qué ocurre |
| --- | --- |
| **Conservar la campaña del PC** | Eliges el progreso del PC para ambos equipos. |
| **Conservar la campaña de Android** | Eliges el progreso del teléfono para ambos equipos. |
| **Decidir después** | Cierras la comparación y ambas campañas siguen disponibles. |

Confirma la campaña por su nombre y reinicia por completo **este dispositivo**. Primero se respaldan ambas copias. Puedes jugar sin conexión con la campaña elegida, también desde Android aunque estés lejos del PC. Solo podrás comparar una copia remota cuando haya llegado completa.

Al reconectar, espera a que Syncthing termine, reinicia el otro dispositivo, deja que sincronice su respuesta y reinicia este. El progreso que hiciste en la rama elegida se conserva cuando llega la respuesta correspondiente. Si los dos equipos eligieron ramas opuestas sin conexión o alguna cambió por separado, las campañas quedan disponibles para otra comparación. Puedes revisar tu elección desde cualquiera.

## Si se detiene la sincronización

[Busca el aviso que aparece en tu dispositivo y qué hacer en cada caso.](docs/TROUBLESHOOTING.es.md#si-se-detiene-la-sincronización)

## Respaldos y restauración

Abre **Ajustes > MinSync > Respaldos de campaña** y selecciona una copia para exportar su ZIP. La carpeta local guarda hasta **10** ZIP previos a una importación en `AutoSync/`, **5** importaciones fallidas en `FailedImports/` y **5** registros de conflicto en `Conflicts/` con las copias de PC y Android. Para restaurar una campaña, cierra ambos juegos, respalda tu progreso actual, desactiva temporalmente la sincronización automática y usa **Ajustes > Datos del juego > Importar datos** con el ZIP elegido. Para restaurar, usa el ZIP exportado desde beta.4 o posterior. La sincronización queda en pausa. Comprueba tus sectores y vuelve a vincular la carpeta original cuando quieras continuar.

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
