# BCU Companion

## Instalación
1. Copia la carpeta `BCU_Companion` dentro de tu carpeta BCU (junto a `packs`, `workspace`, `BCU-0-5-8-8.jar`).
2. Ejecuta `Iniciar_Companion.bat` (o `java -jar BCUCompanion.jar`).

## Datos existentes
Tu carpeta `game_data` (campaigns.json, packs/, backstages/, user_profile/user_save.json) se conserva y se lee tal cual: copia este zip encima y NO borres `game_data`.
Los saves antiguos se migran solos (unlocked_units -> gatos nivel 1; inventory, energía, rango y cleared_stages se mantienen).

## Modos
- **Editor**: `Campaigns` (mapa y stages: categorías → subcapítulos → niveles con bcu_ref, energía, desbloqueos, recompensas, posición en el mapa, fondos, botón Campañas…), `Banners` (pool de gatos con peso, coste multi, gatos por multi, XP por duplicado) y `Evolutions` (nivel máx., curva de XP y reglas de evolución por gato: nivel mínimo O stage custom; marca "Requiere ambos" para Y).
- **Prueba**: `Campaign` (mapa, Attack!, energía, recompensas), `Gacha` (multi = 1500 Cat Food), `Cats` (subir de nivel con XP, evolucionar, equipar), `Lineup` (10 ranuras 2×5), `Progress` (recursos de prueba, Open BCU).
- **Reset**: "Solo progreso" o "Valores de fábrica" (también banners y evoluciones). Gatos iniciales (Lv 1): 000000/0-0 … 000000/8-0 y 000000/267-0.

## Evolución por stage custom + nivel
En Editor → Evolutions marca una regla con **Stage custom** (stage_id de tu campaña), **Nivel mín** y "Stage Y nivel (ambos)". El gato solo puede evolucionar cuando pasaste ese stage Y subiste al nivel (con XP). En Cats la columna Evolución dice qué falta; al ganar el stage se avisa qué gatos quedan pendientes de nivel.

## Companion = datos, BCU = pantalla
Cada cambio escribe en `game_data/user_profile/`: `cats.txt` (todos los gatos: pack/unidad-forma:nivel), `lineup.txt` (equipo de 10) y `unlocked_units.txt`. `CompanionLauncher` (BCUHook.jar) los aplica en BCU: nivel de cada gato y forma limitada a la evolución alcanzada. Recompila `CompanionLauncher.java` contra BCU y reemplaza `BCUHook.jar` para activarlo.

## Estructura del código (`src/companion`)
- `model/` PackInfo, RewardKind, CatRef, CatState, PlayerSave, Banner, EvolutionRule, Catalog (datos puros, a/desde JSON)
- `core/` Json, BcuLocator, PackReader, PackLinker, Defaults, SaveRepository, AppContext, LevelService, EvolutionService, LineupService, GachaService, ProgressService, BattleBridge
- `ui/` AutoSaver, BcuTheme, BcuButton (estética BCU), MainWindow, EditorPanel, TestPanel y sus sub-paneles

## Archivos de datos (`game_data/`)
`campaigns.json` · `packs/<categoria>/category.json` · `backstages/` · `user_profile/user_save.json` · `banners.json` · `catalog.json` · `user_profile/unlocked_units.txt` y `lineup.txt` (se generan al pulsar Attack)

## Integración con BCU
Al pulsar Attack! en un nivel (gasta su energía) se ejecuta BCU con `page.battle.CompanionLauncher` (BCUHook.jar), que abre el stage `pack/mapa-stage`,
carga el equipo del Companion (`--lineup`, forma y nivel incluidos) y escribe `result.json` (victory/defeat).
Una victoria registra el stage_id como completado (desbloquea siguientes niveles y evoluciones ligadas a ese stage) y entrega sus recompensas.
Para activar `--lineup` recompila `CompanionLauncher.java` contra BCU y reemplaza `BCUHook.jar`; el jar anterior sigue funcionando con la alineación seleccionada en BCU.
Si `BCUHook.jar` no está, o el nivel no tiene bcu_ref, se pregunta Victoria/Derrota manualmente.

## Novedades
- **Attack! abre el stage**: `CompanionLauncher` responde "Cancel" solo al aviso *"New jar … is out"* de BCU (bloqueaba `MainBCU.main` y el stage nunca se abría). Usa `--allow-update` para verlo. Además el Companion ahora elige el `BCU-*.jar` más nuevo por número de versión (0-5-10-0 > 0-5-8-8) y la energía solo se gasta cuando BCU ya se abrió.
- **Autoguardado en Editor → Campaigns**: no hay botón *Aplicar*; cada cambio (texto, energía, premios, posición en el mapa…) se guarda a los ~0,35 s, al cambiar de nodo, de modo o al cerrar la ventana.
- **Vincular pack…**: lee `workspace/<pack>/pack.json` de BCU y genera categoría → subcapítulos (mapas) → niveles (stages) con `bcu_ref = pack/mapa-stage`. Es idempotente: repetirlo solo añade lo que falta. En cada nivel, **Elegir stage…** lista pack → mapa → stage y un indicador valida la referencia en vivo. (Los `.pack.bcuzip` cifrados no se pueden listar: usa la referencia a mano.)
- **Premios con desplegable**: *XP*, *Cat Food*, Gato, Ticket de gacha, Item de batalla. XP y Cat Food rellenan solos `reward_type=currency` y `reward_id=xp|cat_food`.

## Compilar
`compilar.bat` (requiere JDK).

## Compatibilidad de versiones (core de BCU ↔ pack ↔ hook)
- Companion lee el **core** de cada `BCU-*.jar` sin ejecutarlo (`AssetLoader.CORE_VER`) y el core de cada pack (`desc.BCU_VERSION`, también en `.pack.bcuzip`).
- Al pulsar Attack! se usa el **BCU más nuevo cuyo core ≥ core del pack**. Si ninguno sirve, se avisa *antes* de abrir BCU (ofrece abrir BCU normal para actualizarlo) en vez de mostrar "Pack … core version is higher than BCU core version".
- `BCUHook.jar` accede a lo que cambia entre versiones por reflexión (`CompanionCompat`): ya no falla con `NoSuchMethodError … StageBasis.isActive()`. Si una API no existe, se omite ese paso y el resultado cae a "manual".
- El Companion cancela el aviso de actualización de BCU al lanzar el stage, por eso el jar nunca se actualizaba solo: actualiza con **Progress → Open BCU**.
- Hook: ahora está en `hook/page/battle/` (se eliminó el antiguo `CompanionLauncher.java` de la raíz). Compílalo con `compilar_hook.bat ..\BCU-x.jar` (genera `BCUHook.jar` en esta carpeta) usando el jar más antiguo que quieras soportar.

## Cats / Shop (Editor) y Shop (Prueba)
- **Editor → Cats / Shop** (reemplaza a *Evolutions*): por gato defines nombre, nivel máx., XP base, **Gato inicial** (se entrega en un save nuevo / Reset, como los 000000/0 a 8 y 267), **Tienda** (pagar con XP o Cat Food, precio y, opcional, un stage que debe estar completado para que aparezca) y sus reglas de evolución (nivel y/o stage). *New cat* o escribir un `pack/id` nuevo crea el gato; *Give now* se lo da a tu save actual.
- **Prueba → Shop**: lista los gatos con precio; *Buy* descuenta XP o Cat Food y añade el gato (nivel 1, forma 0).
- `catalog.json` guarda `start` y `shop {currency, price, stage}` por gato. Un `catalog.json` antiguo se migra solo: los iniciales de fábrica quedan marcados.

## Saves (ranuras)
- Botón **Saves** (barra superior): progreso del jugador, con *Load, New, Duplicate, Rename, Delete*. Cada save guarda gatos, XP, Cat Food, equipo, stages y energía; banners y catálogo (Editor) se comparten entre todos.
- Archivos: `game_data/saves/<nombre>.json`, `saves/_active.txt` (último save usado), `saves/backup/<nombre>.json.bak` (versión anterior). `user_profile/user_save.json` sigue siendo un espejo del save activo.
- Tu save anterior se migra solo a **Save 1**. Si un save queda ilegible se aparta como `.corrupto-*.json.txt` y se recupera del `.bak`.
- Guardado automático en cada acción y al cerrar la ventana; la escritura es atómica (temporal + renombrar).
- **Reset** solo afecta al save activo.

## Imágenes de unidades (carpeta `unit`)
- Copia tus unidades en `BCU_Companion/unit/` con la misma arquitectura que `org/unit` de BCU: `unit/000/f/uni000_f.png`, `unit/000/c/...`, `unit/000/s/...` (f/c/s/u = formas 0/1/2/3). Se crea sola al abrir el Companion, con un `LEEME.txt`.
- Orden de búsqueda por forma: `uniNNN_X.png` (110x85) → `uniNNN_X00.png` (128x128, se recorta) → `udiNNN_X.png` → `ediNNN_X.png`. Si falta una forma se usa la anterior. Lo demás (maanim, mamodel, imgcut, csv) se ignora.
- Packs propios: `unit/<id_pack>/<NNN>/<forma>/uni<NNN>_<forma>.png`. Respaldo: `org/unit` de BCU y `game_data/icons/`.
- Aparecen en Cats, Shop, Lineup y Gacha. **Progress**: *Open unit folder* abre la carpeta, *Reload images* recarga sin reiniciar.

## Subida de nivel y evolución
Si un gato tiene una evolución pendiente (nivel mínimo alcanzado y/o stage cumplido) **no se puede subir más de nivel ni se gasta XP** hasta que evolucione. En Cats, la columna *Coste XP* muestra "— (evoluciona)" y bajo los botones se indica cuánto XP se gastó en cada subida, cuánto queda y cuánto cuesta el siguiente nivel.

## Saves y Backups (dos cosas distintas)
- **Saves** (botón *Saves*) = **progreso del jugador**: gatos, XP, Cat Food, equipo, stages y energía. Varias ranuras: *Load, New, Duplicate, Rename, Delete*.
- **Backups** (botón *Backups*) = **datos del programa**: `campaigns.json`, `packs/*/category.json` (mapas y niveles del Editor), `banners.json` y `catalog.json` (gatos, tienda, evoluciones). **No incluyen los saves.**
- Los backups son **solo manuales** y no se borran solos: *Backup now* los crea, *Restore...* restaura (no pisa los Saves; ofrece guardar antes una copia de lo actual), *Delete* borra los seleccionados (se pueden elegir varios), *Delete all* borra todos y *Open folder* abre `game_data/backups/`. La ventana muestra cuántos hay y cuánto pesan.
- Antes de borrar un **save** (*Backup y borrar*), un nivel/subcapítulo/categoría (Editor) o unos valores de fábrica (Reset) se pregunta si quieres un backup antes. El de un save incluye una copia de ese save; al restaurar solo se devuelve si ya no existe (nunca pisa tus saves actuales). Nada de esto se hace sin preguntar.
- **Save all** guarda todo: campañas y niveles, banners, catálogo y el save activo. Lo mismo ocurre al cerrar la ventana.
- Un `campaigns.json` o `category.json` ilegible se aparta como `*.corrupto-<hora>.json.txt` (no se sustituye por datos de ejemplo) y las campañas existentes nunca se reemplazan por las de ejemplo.
- No se respaldan las imágenes de `backstages/` ni de `unit/` (son archivos tuyos que no cambian desde el Companion).
