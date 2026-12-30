# Abuelos TV

Launcher sencillo para el Haier H50Q800UX (Google TV): Televisión, Netflix y YouTube, con intro «Abuelos TV» al encender.

- `app/`: el launcher (Android, Java, sin dependencias).
- `mac/`: el configurador para Mac (SwiftUI), con los botones «Instalar» y «Deshacer todo».
- `.github/workflows/build.yml`: GitHub compila las dos cosas con las herramientas oficiales y las deja en *Releases → latest*.

## Preparar la tele (una vez)

1. Ajustes › Sistema › Información › pulsa 7 veces en «Compilación del SO» hasta que diga que eres desarrollador.
2. Ajustes › Sistema › Opciones para desarrolladores › activa «Depuración por USB» (y «Depuración por red» si aparece).
3. Apunta la IP: Ajustes › Red e Internet › pulsa en la wifi.

## Usar

1. Descarga `AbuelosTV-Mac.zip` de Releases y descomprímelo.
2. La primera vez: clic derecho en «Abuelos TV» › Abrir › Abrir (no está firmada por Apple).
3. Con el Mac en la misma wifi que la tele: escribe la IP, pulsa «Instalar Abuelos TV» y acepta el aviso en la tele.

Si la TDT no se abre sola: mantén pulsado OK sobre «Televisión» y elige la app de la tele. Se queda guardado.

## Volver atrás

«Deshacer todo» reactiva exactamente lo que se desactivó (la lista se guarda en la propia tele), deja las animaciones de fábrica y desinstala el launcher. Si Google reactivara su pantalla de inicio tras una actualización, basta con volver a pulsar «Instalar».
