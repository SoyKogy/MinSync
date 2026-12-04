# MinSync - Steam Workshop

**Listing title** `MinSync` - **Cover** [preview.png](../preview.png) - **Catalog icon** [icon.png](../icon.png)

Build the local preview with `./gradlew prepareWorkshop`. It places the verified mod and its cover in `build/workshop/MinSync`. Use the text for the corresponding Steam language. The in-game uploader suggests the internal ID `mas` as its title. Use the listing title above when preparing the item. This Workshop draft covers beta.4. On GitHub, sign in, open the latest successful push to `main`, download `MinSync-<commit>` under **Artifacts**, and extract the JAR. [GitHub Actions builds](https://github.com/SoyKogy/MinSync/actions/workflows/commitTest.yml?query=branch%3Amain+event%3Apush)

## English

```bbcode
Continue your Mindustry campaign on PC or Android. Save a sector at home and pick it up on your phone. If both campaigns have changed, you can compare them and choose which one to keep from either device.

[h2]Getting started[/h2]
Install the same Mindustry build, MinSync JAR and content mods on both devices. Use an existing Syncthing share, or pair the devices and share one folder from either of them. Select that folder in Settings > MinSync > Link Syncthing folder on each device. MinSync creates its transfer folder and keeps recovery copies locally.

[h2]Switching devices[/h2]
Save and close the game, wait for Syncthing to show Up to Date, then open the game on the other device. Fully close Android before switching. Once a campaign arrives, you can choose it and play offline after a full restart.

[h2]Backups and support[/h2]
Open Settings > MinSync > Campaign backups to export a recovery ZIP. Target game build 159.7. This beta also completed a campaign round trip on game build 160.5 between Windows and a Galaxy A55 running Android 16.
[url=https://github.com/SoyKogy/MinSync]Setup guide and source[/url] - [url=https://github.com/SoyKogy/MinSync/issues]Report an issue[/url]
GPL-3.0. Based on MindustryAutoSync by ascpial.

This fork was conceived, structured, and directed by SoyKogy, while its code and documentation were written entirely by AI. Unexpected bugs may exist. If you encounter any problem, please open a GitHub issue or contact @SoyKogy on Discord.
```

## Español

```bbcode
Continúa tu campaña de Mindustry en PC o Android. Guarda un sector en casa y retómalo en el teléfono. Si jugaste en ambos dispositivos, puedes comparar las dos campañas y elegir con cuál seguir desde cualquiera de ellos.

[h2]Primeros pasos[/h2]
Instala la misma versión de Mindustry, el mismo JAR de MinSync y los mismos mods de contenido en ambos dispositivos. Usa una carpeta que ya compartan en Syncthing o vincula ambos dispositivos y comparte una carpeta desde cualquiera de ellos. Selecciónala en Ajustes > MinSync > Vincular carpeta de Syncthing en cada dispositivo. MinSync prepara su subcarpeta y guarda los respaldos localmente.

[h2]Cambiar de dispositivo[/h2]
Guarda y cierra el juego, espera a que Syncthing indique Al día y abre Mindustry en el otro dispositivo. En Android, cierra el juego por completo antes de cambiar. Una vez recibida una campaña, puedes elegirla y jugar sin conexión tras reiniciar el juego.

[h2]Respaldos y ayuda[/h2]
Abre Ajustes > MinSync > Respaldos de campaña para exportar un ZIP. Versión objetivo del juego 159.7. Con la versión 160.5 también verificamos que una campaña podía ir de Windows a un Galaxy A55 con Android 16 y volver al PC.
[url=https://github.com/SoyKogy/MinSync/blob/main/README.es.md]Guía y código fuente[/url] - [url=https://github.com/SoyKogy/MinSync/issues]Informar de un problema[/url]
GPL-3.0. Basado en MindustryAutoSync de ascpial.

Este fork fue ideado, estructurado y dirigido por SoyKogy, mientras que su código y documentación fueron escritos enteramente mediante IA. Pueden existir errores inesperados. Si encuentras cualquier problema, abre un issue en GitHub o contacta a @SoyKogy en Discord.
```
