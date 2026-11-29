# BT Mando

Convierte un teléfono Android (9 o superior) en un mando Bluetooth real (perfil HID).
Incluye stick izquierdo, A/B/X/Y, L1/R1, Select y Start.

## Obtener el APK con GitHub (sin instalar nada)

1. Descomprime el zip. Entra a la carpeta `BTMando`.
2. Entra a github.com y crea una cuenta (o inicia sesión).
3. Toca **+** > **New repository**. Nombre: `BTMando`. Elige **Public** y toca **Create repository**.
4. En la página del repositorio toca el enlace **uploading an existing file**.
5. Arrastra TODO el contenido de la carpeta `BTMando` (no el zip), incluida la carpeta `.github`. Toca **Commit changes**.
6. Abre la pestaña **Actions**. Se ejecuta **Build APK** solo y tarda unos 3 a 5 minutos. Si no aparece, toca **Build APK** > **Run workflow**.
7. Cuando salga la marca verde, abre la ejecución y baja hasta **Artifacts**. Descarga **BTMando-apk**.
8. Descomprime lo descargado. Dentro está `app-debug.apk`. Pásalo al teléfono e instálalo (permite "instalar apps desconocidas").

Si la carpeta `.github` no se subió: en el repositorio toca **Add file** > **Create new file**, escribe `.github/workflows/build.yml` como nombre y pega el contenido del archivo `build.yml` de esa carpeta.

Si la ejecución sale en rojo, copia las últimas líneas del registro y mándaselas a Claude.

## Usar

1. Abre BT Mando en el teléfono y concede el permiso de Bluetooth.
2. Pulsa **Visible**.
3. En la tablet: Ajustes > Bluetooth > vincular dispositivo nuevo y elige el teléfono.
4. En el teléfono pulsa **Conectar** y elige la tablet. También puedes conectar desde la tablet.
5. Abre Untitled Goose Game en la tablet y pulsa A en el mando para que entre el segundo ganso.

## Notas

- Algunos teléfonos (sobre todo con capas del fabricante) no permiten el modo HID Device. La app avisa si es el caso.
- Si el juego no detecta el segundo jugador, es una limitación de esa versión del juego.
- Android Studio también sirve: File > Open sobre esta carpeta y Build > Build APK(s).
