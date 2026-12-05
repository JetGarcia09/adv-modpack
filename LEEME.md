# Modpack A.D.V III con actualización automática (Prism Launcher + packwiz)

Cómo funciona: esta carpeta se sube a GitHub (gratis) y GitHub la publica como página web. Cada jugador usa
**Prism Launcher** con la instancia «A.D.V III»; **cada vez que abre el juego**, Prism revisa esa página y descarga
solo lo que cambió (tus mods nuevos, mods quitados, etc.). Tú solo compilas y publicas.

Qué hay aquí:

| Archivo | Para qué |
|---|---|
| `PUBLICAR.bat` | Copia tus 8 mods recién compilados, prepara el pack (`pack.toml`, `index.toml`). |
| `CREAR_INSTANCIA.bat` | Crea `A.D.V III (Prism).zip` (en Descargas) para darle a los jugadores. |
| `mods/*.pw.toml` | Los mods de Modrinth (Sodium, Cloth Config…): se descargan de Modrinth, no de tu GitHub. |
| `mods/adv*.jar` | Tus mods (los pone `PUBLICAR.bat`). |
| `config/` | Ajustes iniciales de cliente. Solo se ponen **la primera vez**; no pisan lo que cada jugador cambie. |
| `herramientas/` | El programa que hace todo (`Publicar.java`), sus ajustes y el instalador de packwiz. No se publica. |

---

## A. Preparación (una sola vez, ~15 min)

1. **Cuenta de GitHub**: si no tienes, créala en https://github.com/signup.
2. **GitHub Desktop**: instálalo desde https://desktop.github.com e inicia sesión con esa cuenta.
3. **Compila los mods** como siempre con `compilar_modpack.bat` (deja los .jar en `Descargas\ADV_III_modpack\mods`).
4. Doble clic en **`PUBLICAR.bat`**. Debe terminar con «Listo: … archivos en el pack».
5. En **GitHub Desktop**:
   1. *File → Add local repository…* → elige la carpeta `Descargas\ADV_pack` → *Add repository*.
   2. Dirá «This directory does not appear to be a Git repository». Pulsa **create a repository**.
   3. Se abre «Create a repository». **No cambies** *Name* ni *Local path* (deben seguir apuntando a `ADV_pack`).
      *Git ignore*: None. *License*: None. → **Create repository**.
   4. Arriba pulsa **Publish repository**. En esa ventana, en *Name* escribe **`adv-modpack`** (todo en minúsculas)
      y **QUITA la marca de «Keep this code private»** (GitHub Pages gratis solo funciona con repositorios
      públicos). → **Publish repository**. (La primera vez tarda un poco: sube unos 60 MB.)
6. En el navegador, entra a tu repositorio (`https://github.com/TU_USUARIO/adv-modpack`):
   *Settings* → (menú izquierdo) *Pages* → *Source*: **Deploy from a branch** → *Branch*: **main** y **/ (root)** → **Save**.
   Espera 1–3 minutos y recarga: arriba saldrá «Your site is live at `https://TU_USUARIO.github.io/adv-modpack/`».
7. **Comprueba** abriendo `https://TU_USUARIO.github.io/adv-modpack/pack.toml` en el navegador: debe verse texto
   que empieza por `name = "A.D.V III"`. Si sale error 404, espera un par de minutos más.
8. Doble clic en **`CREAR_INSTANCIA.bat`**: escribe tu usuario de GitHub y el nombre del repositorio (`adv-modpack`).
   Crea **`Descargas\A.D.V III (Prism).zip`**. Ese es el archivo para los jugadores (solo se les da una vez).
9. **Pruébalo tú** antes de pasárselo a nadie (sección B).

## B. Lo que hace cada jugador (una sola vez)

1. Instala **Prism Launcher** desde https://prismlauncher.org/download (el instalador normal; no hace falta
   descargar el código de GitHub).
2. Abre Prism → arriba a la derecha *Accounts* (Cuentas) → *Manage Accounts* → **Add Microsoft** → inicia sesión.
3. **Add Instance** (Añadir instancia) → **Import** (Importar) → elige `A.D.V III (Prism).zip` → OK.
4. Doble clic en la instancia «A.D.V III». La primera vez sale una ventanita de packwiz que descarga todos los mods
   (y, si Prism lo pide, deja que descargue Java 21). Luego abre Minecraft.

A partir de ahí, **cada vez que abran el juego** se actualiza solo.

## C. Cada vez que actualices el modpack

1. `compilar_modpack.bat` (como siempre).
2. Doble clic en **`PUBLICAR.bat`**.
3. **GitHub Desktop**: abajo a la izquierda escribe un resumen (p. ej. «Día 5») → **Commit to main** → arriba
   **Push origin**.
4. Listo. GitHub tarda unos minutos en publicarlo (hasta ~10 por la caché). Los jugadores lo reciben al abrir el juego.

## C2. Subir los mods al servidor (DatHost)

`SUBIR_SERVIDOR.bat` (o contestar **S** al final de `PUBLICAR.bat`) sube al servidor **solo tus adv*.jar**: si el
servidor ya tiene ese archivo no hace nada; si no, sube el nuevo y borra la versión vieja de ese mismo mod. **No toca
`config/`, el mundo, `server.properties` ni los demás mods.** Al final pregunta si reinicia el servidor (los mods nuevos
solo cargan al reiniciar; reiniciar saca a los que estén jugando).

La primera vez pide el **correo de DatHost** y el **ID del servidor** (en DatHost abre el servidor: es lo que va después de
`/servers/` en la dirección del navegador) y los guarda en `herramientas\servidor.properties`, que **no se sube a
GitHub**. La **contraseña** se pide cada vez y no se guarda. Si tus mods en el servidor no están en `mods/`, cambia
`carpeta_mods` en ese archivo.

**La primera vez**, revisa en el administrador de archivos de DatHost que en `mods/` no haya copias de tus mods con un
nombre distinto (p. ej. renombradas a mano): el programa solo reconoce `advcore-…jar`, `advstuff-…jar`, etc.

## D. Problemas típicos

- **`PUBLICAR.bat` dice que no encuentra Java**: usa el mismo PC donde compilas (ahí ya hay Java 21), o instala
  Java 21 de https://adoptium.net.
- **«Faltan los .jar de …»**: compila antes con `compilar_modpack.bat`.
- **Al abrir el juego, packwiz da error de descarga o de hash**: acabas de publicar y GitHub aún sirve la versión
  anterior. Espera 10 minutos y vuelve a abrir.
- **No sale la ventanita de packwiz**: en Prism, clic derecho en la instancia → *Edit* → *Settings* → *Custom commands*:
  tiene que estar marcado y con `"$INST_JAVA" -jar packwiz-installer-bootstrap.jar https://…/pack.toml`.
- **Cambiar la memoria, la versión de NeoForge o el nombre**: `herramientas\ajustes.properties`, y vuelve a hacer
  `CREAR_INSTANCIA.bat` (memoria y NeoForge de la instancia) y `PUBLICAR.bat`.
- **Añadir o quitar mods de Modrinth**: pídeselo a Claude (crea o borra su `.pw.toml`) y luego `PUBLICAR.bat` + Push.
  Un mod quitado se borra solo de los jugadores.
- **El servidor** no se actualiza con esto: sigue copiando tus .jar a su carpeta `mods` como hasta ahora.

> Ojo: el repositorio es público, así que cualquiera con el enlace puede descargar tus .jar.
