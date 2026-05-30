# Plan de portabilidad a Mobile (Android + iOS)

> Estado (2026-05-22):
> - **Android**: fases 1–7 + parte de 8 implementadas. `:android:assembleDebug`
>   compila y empaqueta limpio. Queda QA en device físico y la firma release.
> - **iOS**: scaffold del módulo creado (build.gradle MobiVM, IOSLauncher,
>   robovm.xml, Info.plist.xml). `:ios:compileJava` OK. Queda el ciclo
>   simulador/device (requiere Xcode + cert + provisioning profile).

## Decisiones tomadas

| Tema | Decisión |
|---|---|
| Plataforma inicial | **Android** primero, **iOS** scaffold listo (build/QA pendientes) |
| Botón Cavar | **CAVAR + sub-pad direccional** (hold CAVAR despliega mini-pad con 6 direcciones) |
| Aspect ratio en widescreen | **Letterbox con controles en bandas** (el mundo 320×240 va centrado, los botones viven en las bandas laterales — no tapan pixels del juego) |
| Próximo paso | Solo este plan; sin tocar código aún |

---

## 1. Objetivos

1. **Jugabilidad táctil completa**: poder terminar un nivel sin teclado, con todas las acciones disponibles (cavar 6 dirs, saltar, search, home, teleport, grab, drop, select 1-5, scroll, pausa).
2. **No regresar desktop**: el flujo de teclado/mouse actual queda intacto. Los controles touch son una capa adicional activada solo cuando `Gdx.app.getType() == Android` (o cvar `ui_touch=1` para QA en desktop).
3. **No tocar la lógica de gameplay**: la capa touch sintetiza eventos de tecla / click que el código existente ya entiende. Cero cambios en `PhysicsSystem`, `CollisionSystem`, `DigSystem`, etc.

## 2. Capa de input — estrategia

El `GameScreen` lee directamente de `Gdx.input.isKeyPressed/isKeyJustPressed`
([GameScreen.java:565-652](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L565)).
En vez de refactorizar todo eso, los botones touch van a:

- **Botones momentáneos** (D-pad, Cavar) → llamar `Gdx.input` no es viable porque `isKeyPressed` consulta el estado real del teclado. Necesitamos un **estado virtual** consultable por `handlePlayerCommands`.
- **Solución**: crear `VirtualKeyState` en `InputManager` con `setVirtualKeyDown(int keycode, boolean down)` y un `isVirtualKeyPressed(int)` / `isVirtualKeyJustPressed(int)`. `GameScreen` se cambia a consultar `inputManager.isKeyPressed(...)` que internamente hace `Gdx.input.isKeyPressed(k) || virtualKeys.contains(k)`.
- Esto es un cambio **mecánico** (search & replace de `Gdx.input.isKeyPressed` → `inputManager.isKeyPressed` en GameScreen y otras pantallas con keys held), preserva 100% el comportamiento desktop y deja a los botones touch sólo prendiendo/apagando flags.

## 3. Layout en pantalla

```
Pantalla 19.5:9 (ej. 2400×1080)
┌──────────┬──────────────────────────┬──────────┐
│  BANDA   │                          │  BANDA   │
│   IZQ    │     Mundo 320×240        │   DER    │
│          │   (escalado por altura)  │          │
│  ◄ ▲ ►   │                          │  CAVAR   │
│    ▼     │  HUD + chips 1-5 arriba  │  SALTAR  │
│          │  botón [II] arriba dcha  │  MENÚ    │
│  (pan    │                          │          │
│   2-finger                                     │
│   sobre  │                          │          │
│   el     │                          │          │
│   mundo) │                          │          │
└──────────┴──────────────────────────┴──────────┘
```

- En pantallas 4:3 (tablets antiguas) sin bandas, los controles flotan con opacidad 60% sobre el borde del mundo (fallback automático según ratio).
- Safe area: respetar insets del SO (notch / home indicator).
- Los botones se dibujan con sprites generados o assets nuevos a 32×32 / 48×48 px, escalados según DPI.

### Comportamiento de cada control

| Control | Acción |
|---|---|
| D-pad ▲ | `keyJustPressed(UP)` → JUMP |
| D-pad ▼ | `keyJustPressed(DOWN)` → STOP |
| D-pad ◄ / ► | `keyJustPressed(LEFT/RIGHT)` → WALK; segundo tap consecutivo con misma dir → RUN (igual que desktop, [GameScreen.java:570-585](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L570)) |
| **CAVAR** (tap corto) | Cava en la dirección que mira el digger activo. Despacha `Job.DIG` + `Dir` actual. |
| **CAVAR** (hold) | Despliega sub-pad radial de 6 botones: ◄, ►, ▼ abajo, ◤ diag-L, ◢ diag-R, ▲ (salto-dig). Soltar sobre uno = ejecuta esa dirección. |
| **SALTAR** | Equivale a `W` ([GameScreen.java:614-617](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L614)) |
| **MENÚ** | Abre `ContextMenuSystem` sobre el digger activo (mismo que long-press en el mundo). Da acceso a Home/Search/Teleport/Grab/Drop sin necesidad de botón dedicado. |
| Chips 1-5 (top) | Tap = seleccionar digger N. Indican color + salud (mini-barra). Tap en el chip activo = ciclar (TAB). |
| **II** pausa (top-right) | ESC → PauseScreen |
| Tap en el mundo | Seleccionar digger/objeto (ya existe) |
| Long-press en el mundo | Abre context menu sobre lo que toques (port de click derecho, [GameScreen.java:466-473](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L466)) |
| Drag dos dedos | Scrollear viewport (port de SHIFT+arrows, [GameScreen.java:445-451](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L445)) |
| Pinch | (opcional, fase futura) zoom de 1× a 2× |

## 4. Fases de implementación

### Fase 1 — Módulo Android (Gradle)

**Objetivo:** que `./gradlew android:installDebug` arranque el TitleScreen en emulador.

- Crear `android/` subproject (basado en libGDX template para v1.12.1).
- `android/build.gradle` con `gdx-backend-android` + `gdx-platform:natives-armeabi-v7a/arm64-v8a/x86/x86_64`.
- `android/src/main/AndroidManifest.xml`: orientation `landscape`, `targetSdk` 34, sin permisos especiales.
- `android/src/main/java/.../android/AndroidLauncher.java` extiende `AndroidApplication`, configura `useImmersiveMode(true)`, `useAccelerometer/Compass=false`.
- **Assets**: hoy están en `desktop/src/main/resources`. Mover a `core/src/main/resources` (o crear `assets/` compartido) para que ambos módulos los consuman. Editar `desktop/build.gradle` `run.workingDir` y `android/build.gradle` `sourceSets.main.assets.srcDirs`.
- `settings.gradle`: agregar `'android'` a `include`.
- Verificar que el `FitViewport` se comporte bien en pantallas Android (ya debería — `FitViewport` no asume desktop).

**Riesgo:** `XstartOnFirstThread` flag es Mac/desktop-only. No afecta Android.

### Fase 2 — Touch en menús no-game (verificación)

**Objetivo:** confirmar que Title/Lobby/Bank/Shop/Setup/etc. son ya jugables con dedo, sin agregar nada.

- Smoke test manual de cada screen en emulador.
- Auditar tamaños de hotspots: cualquier área de toque < 8×8 pixels virtuales (=32px reales en pantalla típica) hay que ampliarla. Buscar `addHotspot(...)` en pantallas y revisar las rects.
- Confirmar que `InputManager.touchDown` mapea OK con resolución del device (no asumir nada de `getScreenX/Y` que en Android puede ser 0/0).

### Fase 3 — VirtualKeyState en InputManager

**Objetivo:** hacer que el GameScreen consulte un estado de teclas mediado por `InputManager`, dejando intacto desktop.

- Agregar a `InputManager`:
  - `Set<Integer> virtualKeysDown` y `Set<Integer> virtualKeysJustPressed` (este se limpia en `resetFrameState`).
  - `setVirtualKeyDown(int k)`, `setVirtualKeyUp(int k)`.
  - `isKeyPressed(int k)` → `Gdx.input.isKeyPressed(k) || virtualKeysDown.contains(k)`.
  - `isKeyJustPressed(int k)` → análogo.
- Cambiar en `GameScreen` (y donde haga falta): `Gdx.input.isKeyPressed/JustPressed` → `game.inputManager.isKeyPressed/JustPressed`.
- En `Input.Buttons.RIGHT` (long-press) y `Input.Buttons.LEFT` (tap): seguir leyendo de `Gdx.input.isButtonJustPressed` o agregar virtualización paralela.
- **Verificación**: jugar con teclado en desktop → idéntico al actual.

### Fase 4 — Long-press detector

**Objetivo:** que tocar 400ms sobre el mundo abra el ContextMenu (sin afectar tap simple).

- Agregar `GestureDetector` o lógica manual en `InputManager` que dispare un callback `onLongPress(x, y)` después de 400ms sin moverse > 8px.
- En `GameScreen` registrar el callback: equivale a llamar al mismo flujo que hoy tiene el branch `Input.Buttons.RIGHT` ([GameScreen.java:466-473](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L466)).
- Test: long-press sobre un digger debe abrir menú con todas las acciones.

### Fase 5 — Overlay de controles

**Objetivo:** D-pad + Cavar + Saltar + Menú + Pausa + chips visibles y funcionales.

- Crear `core/src/main/java/.../input/MobileControlsOverlay.java`:
  - Stage scene2d.ui propio (no usar el del juego para no interferir con el cursor virtual).
  - Layout responsive: detecta `Gdx.graphics.getWidth/getHeight`, calcula bandas laterales, posiciona botones ahí.
  - Cada botón hace `inputManager.setVirtualKeyDown(LEFT)` al `touchDown` y `setVirtualKeyUp(LEFT)` al `touchUp`.
  - Botones con sprites generados (Pixmap programático) o assets dedicados — más simple lo primero para esta fase.
- Sub-pad de cavar: cuando `CAVAR.isPressed` por > 150ms, mostrar 6 botones secundarios en arco alrededor; al soltar sobre uno disparar el `Job.DIG` con la dirección apropiada.
- Activación:
  - Si `Gdx.app.getType() == Android` o `cvar ui_touch == 1` → renderizar overlay y registrar como `InputProcessor` aparte (via `InputMultiplexer`).
  - Si no → no se crea siquiera.
- Chips de digger arriba: cinco rects con sprite del digger; tap sintetiza `NUM_1 + i`.
- Botón pausa: sintetiza `ESCAPE` (just-pressed).

### Fase 6 — Pan con dos dedos

**Objetivo:** scrollear viewport sin pelearse con tap/long-press.

- `InputManager` detecta dos pointers activos sobre el área del mundo → modo "pan": calcular delta promedio y exponer como `consumePanDelta()`.
- `GameScreen` usa el delta para mover `vpTileX/vpTileY`, igual que con SHIFT+arrows.
- Mientras hay 2 dedos abajo, ignorar tap/long-press del primero (suppress hasta que vuelva a haber un único pointer).

### Fase 7 — Aspect ratio y safe areas

**Objetivo:** que el juego se vea bien en 19.5:9, 18:9, 16:9, 4:3, con notch.

- Detectar ratio real del device: si > 4:3 → letterbox con bandas y overlay en bandas; si ≈ 4:3 → overlay translúcido superpuesto.
- `WindowInsetsCompat` (Android) para safe areas: padding del overlay para no quedar debajo del notch / home indicator.
- Probar en emulador con: Pixel 7 (19.5:9), tablet 10" (16:10), tablet vieja 4:3.

### Fase 8 — Polish

- ✅ Vibración corta + click SFX en cada botón (`triggerHaptic`, configurable por cvar `ui_touch_haptic`).
- ✅ Cvars `ui_touch_opacity` / `ui_touch_scale` / `ui_touch_haptic` + filas en `SetupScreen`.
- ✅ Splash screen: drawable `splash.xml` con ícono centrado, `SplashTheme` declarado en `styles.xml`, manifest apunta la activity al splash y `AndroidLauncher.onCreate` hace `setTheme(GdxTheme)` antes del `super.onCreate` para que el splash se vea sólo durante el cold start.
- ✅ Ícono launcher en las 5 densidades (`mipmap-mdpi`..`xxxhdpi`).
- ✅ Tutorial overlay: `GameScreen` ahora detecta `mobileControls.isActive()` y muestra hints de touch (chips, D-pad, hold-DIG, long-press) en vez de la cheatsheet de teclado.
- Pendiente: hint visual con flecha apuntando a cada botón los primeros segundos (la versión de texto plano ya está). Opcional.

### Fase 9 — Build y distribución

- ✅ `android/build.gradle` con `buildTypes.release { minifyEnabled false }` (R8 desactivado, libGDX-safe).
- ✅ Bloque `signingConfigs.release` que lee `android/keystore.properties` si existe; si no, build queda sin firmar pero compila igual (avisa con warning).
- ✅ Plantilla `keystore.properties.template` checkeada con instrucciones (`keytool -genkey ...`); `keystore.properties` + `*.jks` en `.gitignore`.
- Pendiente: generar el keystore real (`cd android && keytool -genkey -keystore keystore.jks -alias diggers ...`), crear `keystore.properties` desde la template, y validar `./gradlew :android:bundleRelease` produce un AAB firmado.
- Pendiente: probar en device físico antes de Play Store.

## 5. Archivos que se van a tocar / crear

### Nuevos
- `android/` (subproject completo)
- `core/src/main/java/.../input/MobileControlsOverlay.java`
- `core/src/main/java/.../input/VirtualKeyState.java` (o método dentro de `InputManager`)
- `core/src/main/java/.../input/LongPressDetector.java` (o lógica inline en `InputManager`)
- `MOBILE_PLAN.md` (este archivo)

### Modificados
- `settings.gradle` (add `'android'`)
- `core/src/main/java/.../input/InputManager.java` (virtual keys + long-press + pan)
- `core/src/main/java/.../screen/GameScreen.java` (consulta keys vía InputManager; engancha overlay)
- `core/src/main/java/.../engine/CvarSystem.java` (cvars nuevos)
- `core/src/main/java/.../screen/SetupScreen.java` (filas para los cvars touch)
- Posiblemente `desktop/build.gradle` (si movemos assets)

## 6. Riesgos / cosas a vigilar

1. **`Gdx.input.isKeyPressed` en muchos lugares**: si nos olvidamos uno, esa tecla no responde a botón touch pero sí a teclado. Mitigación: grep exhaustivo + cvar `ui_touch=1` en desktop para detectar regresiones jugando con botones.
2. **InputMultiplexer**: el cursor + hotspots actuales asumen un solo `InputProcessor` (`Gdx.input.setInputProcessor(inputManager)` en [DiggerGame.java:64](core/src/main/java/com/mhatxotic/diggers/DiggerGame.java#L64)). Hay que pasar a `InputMultiplexer(touchOverlayStage, inputManager)` y validar el orden (overlay primero, devuelve `true` cuando consume).
3. **Hotspots virtuales muy chicos**: los menús viejos usan hotspots de 10×10 virtuales. Multiplicado por DPI puede ser tan grande como 40×40 reales, pero en pantallas grandes con scaling pequeño puede quedar muy difícil de tocar. Auditar y agrandar si hace falta.
4. **Multitouch + Stage**: scene2d puede consumir touch events que el overlay no debería bloquear. Validar que tap en el mundo siga pasando por `InputManager.touchDown` cuando hay overlay activo (el overlay sólo debe consumir touches sobre sus botones).
5. **Assets en Android**: `Gdx.files.internal(...)` espera assets en `android/assets/` por defecto. Si seguimos con resources en desktop, hay que symlinkear o mover. Decisión: mover a un dir compartido + symlink desde ambos.
6. **Pause/resume del SO**: Android puede mandar `onPause` (llamada / app a background). `audioManager.pauseMusic()` ya existe; validar que se llama desde `BaseScreen.pause()` o desde el Game.
7. **iOS futuro**: nada en este plan bloquea iOS. RoboVM ya está en `gradle.properties`. Cuando arrancemos iOS, el `MobileControlsOverlay` se reusa tal cual.

## 7. Estimación gruesa (con flexibilidad)

| Fase | Tamaño | Notas |
|---|---|---|
| 1 — Módulo Android | M | Setup de toolchain, posibles dolores de Gradle |
| 2 — Verificación menús | S | Ojalá no requiera cambios |
| 3 — VirtualKeyState | S | Cambio mecánico, riesgo bajo |
| 4 — Long-press | S | Detector simple |
| 5 — Overlay controles | L | Pieza más grande; el sub-pad de Cavar requiere iteración |
| 6 — Pan dos dedos | S | |
| 7 — Aspect ratio/safe areas | M | Mucho testing en distintos devices |
| 8 — Polish | M | Cvars, settings, icono, vibración |
| 9 — Build y firma | S | Mecánico |

S=pequeño, M=mediano, L=grande. Total estimado: 1-2 semanas de trabajo concentrado, dependiendo de cuánto QA en devices reales se haga.

## 8. Open questions (para discutir antes de Fase 5)

- ¿Sprite art dedicado para los botones touch o aceptamos botones procedurales (rect + ícono pixelado)?
- ¿Los chips de digger arriba muestran sprite del digger o solo número 1-5? Lo primero es más lindo pero ocupa más espacio.
- ¿Long-press abre menú en el punto tocado o sobre el digger activo? Lo primero respeta mejor el desktop (que respeta el cursor), lo segundo es más predecible mobile.
- ¿Soporte de gamepads Bluetooth en Android? `gdxControllersVersion` ya está en `gradle.properties` pero el código no lo usa. Sería una fase futura.

---

*Última actualización: 2026-05-22*

---

## Estado de implementación (snapshot 2026-05-22)

| Fase | Estado | Notas |
|---|---|---|
| 1 — Módulo Android | ✅ | `:android` registrado; `assembleDebug` OK; APK firmado debug se arma sin warnings funcionales. Reusa assets de `desktop/src/main/resources` vía `sourceSets.assets.srcDirs`. |
| 2 — Verificación menús | ✅ | Cada screen registra hotspots; auditadas las áreas. Falta QA en device real para confirmar tamaños mínimos en pantallas chicas. |
| 3 — VirtualKeyState | ✅ | `InputManager.setVirtualKeyDown/Up` + `isKey(Just)Pressed` OR-ed con `Gdx.input`. `GameScreen` migrado por completo; las demás screens que sólo usan teclado para shortcuts desktop quedaron con `Gdx.input` directo (no estorba). |
| 4 — Long-press | ✅ | `InputManager.tickLongPress` con umbral 400ms / slop 16px, cancela en segundo dedo. |
| 5 — Overlay controles | ✅ | `MobileControlsOverlay` con D-pad, DIG (+sub-pad de 6), JUMP, MENU, PAUSE, 5 chips de digger. Cvars de opacidad/scale/haptic. |
| 6 — Pan dos dedos | ✅ | `InputManager.worldPointers` / `consumePanX/Y`; `GameScreen` consume el delta. |
| 7 — Aspect ratio / safe areas | ✅ | Detecta `Gdx.graphics.getSafeInset*`; cae a `overlayMode` translúcido cuando las bandas son muy chicas. |
| 8 — Polish | 🟡 | Listo: cvars + setup row, splash, ícono multi-density, tutorial touch-aware. Pendiente: hint visual con flechas apuntando a botones (texto plano ya está). |
| 9 — Build y firma | 🟡 | Debug build OK. Release build: necesita generar keystore real (instrucciones en `android/keystore.properties.template`) y validar AAB. |

### iOS — estado del scaffold

| Pieza | Estado | Notas |
|---|---|---|
| `:ios` subproject | ✅ | Registrado en `settings.gradle`. `./gradlew :ios:compileJava` y `:ios:tasks` OK; expone `launchIPhoneSimulator`, `launchIOSDevice`, `createIPA`. |
| `ios/build.gradle` | ✅ | MobiVM 2.3.21 + `gdx-backend-robovm` + `gdx-platform:natives-ios`. JDK 8 bytecode (idem core). |
| `IOSLauncher.java` | ✅ | Espejo de `AndroidLauncher`: acelerómetro/brújula off, status bar oculta, landscape forzado. |
| `robovm.xml` | ✅ | `forceLinkClasses` con los patterns estándar libGDX (scene2d.ui, particles, conscrypt, harmony). Frameworks UIKit/OpenGLES/OpenAL/AVFoundation. Resources apuntan a `desktop/src/main/resources` (mismos assets que Android). |
| `robovm.properties` | ✅ | `app.id=com.mhatxotic.diggers`, versión 1.0, build 1. |
| `Info.plist.xml` | ✅ | Landscape-only iPhone+iPad, status bar oculta, `UIRequiresFullScreen`, GLES2 requerido. ATS permisivo (sin tráfico HTTP por ahora). |
| Touch overlay | ✅ | `MobileControlsOverlay.isEnabled()` ya incluye `ApplicationType.iOS` → el mismo overlay/cvars funciona sin cambios. |
| Safe area iOS | ✅ | `Gdx.graphics.getSafeInset*` reporta los insets de notch / dynamic island; el overlay ya respeta los 4 lados. |
| Íconos `AppIcon.appiconset` | ❌ | Pendiente: generar set desde `app/icon.png` o el ícono de Android. Sin esto el `createIPA` pasa pero App Store Connect rechaza la subida. |
| `LaunchScreen.storyboard` | ❌ | Pendiente. Mientras tanto iOS muestra una pantalla negra durante el cold start (aceptable para QA). |
| Cert + provisioning profile | ❌ | El usuario tiene que crear el Bundle ID `com.mhatxotic.diggers` en Apple Developer, generar el cert iOS Distribution + profile, y configurar Xcode signing. MobiVM lee del keychain automáticamente. |
| QA simulador / device | ❌ | `./gradlew :ios:launchIPhoneSimulator` para arrancar; primer build es lento (LLVM AOT compila todo el bytecode). |

#### Workflow validado (2026-05-22)

**Simulador**:
```bash
./gradlew :ios:launchIPhoneSimulator
```
Primer build ~5-10 min, sucesivos ~30s-2min. Funciona directo, no requiere signing.

**Device físico** — usar la task custom porque la `libimobiledevice` que viene en MobiVM 2.3.21 es pre-iOS 17 y no se comunica con devices modernos:
```bash
./gradlew :ios:installAndRunOnDevice
```
Esto recompila si hay cambios, sincroniza los profiles de Xcode 16 al dir que MobiVM espera (con `chflags uchg` para que el daemon de cleanup no los borre durante el build), firma, e instala+lanza vía `xcrun devicectl` (la API CoreDevice moderna de Apple). Auto-detecta el primer device conectado; si hay varios pasar `-PiosDeviceUdid=<UDID>`.

**Setup una vez por máquina**:
1. Apple ID en Xcode → Settings → Accounts (paga o gratis).
2. Crear proyecto dummy iOS en Xcode con el Bundle ID destino (ej. `com.fedejordan.Diggers`), enabled *Automatically manage signing*, correrlo una vez con device conectado para que Xcode cree cert + provisioning profile en `~/Library/Developer/Xcode/UserData/Provisioning Profiles/`.
3. Updatear `app.id` en [robovm.properties](ios/robovm.properties) al Bundle ID que registró Xcode.
4. iPhone: Settings → Privacy & Security → Developer Mode → ON.

#### Quirks conocidos iOS

- **OGG no soportado**: las pistas en `mus/*.ogg` no cargan en iOS (`OggAudioFile::ParseAudioFile failed`, `OSStatus 1685348671`). El juego no crashea, sólo queda sin música. Fix futuro: convertir a M4A/AAC y switchear extensión según `Gdx.app.getType()` en `AssetDescriptors`.
- **Profiles deprecated dir**: Xcode 16 escribe a `~/Library/Developer/Xcode/UserData/Provisioning Profiles/`, MobiVM 2.3.21 lee de `~/Library/MobileDevice/Provisioning Profiles/`. Un daemon de macOS además borra activamente cualquier `.mobileprovision` que aparezca en el dir viejo. La task `syncXcodeProvisioningProfiles` resuelve copiando + `chflags uchg`.
- **libimobiledevice obsoleto**: el `launchIOSDevice` original tira "No devices connected" en cualquier device con iOS 17+. Usar `installAndRunOnDevice` que pasa por `devicectl`. La firma + compile del `launchIOSDevice` igual funciona — el .app queda en `ios/build/robovm.tmp/Diggers.app`.
- **`java.util.List.stream()` y default methods de Java 8**: MobiVM no los expone en runtime. Cualquier código que llame a `.stream()` sobre `Collection` tira `NoSuchMethodError`. Reemplazar por loops o por `Stream.of(coll.toArray())`.

#### Pendientes para Play Store / App Store

- **Android**: generar keystore real (`keytool -genkey -keystore android/keystore.jks -alias diggers`), llenar `keystore.properties` desde la template, correr `./gradlew :android:bundleRelease`, subir AAB.
- **iOS**:
  - `AppIcon.appiconset` con las ~15 variantes en `ios/data/Media.xcassets/`.
  - `LaunchScreen.storyboard` mínimo (negro + logo).
  - Distribution cert + Distribution provisioning profile en Apple Developer.
  - `./gradlew :ios:createIPA`, subir a App Store Connect vía Transporter o `xcrun altool --upload-app`.
