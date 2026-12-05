# Despliegue en internet (servidor propio con Proxmox) y configuración de cuentas

El sistema se publica con **Docker Compose** (`docker-compose.yml`): PostgreSQL, la aplicación y
Caddy (HTTPS automático con Let's Encrypt). Al iniciar, la aplicación crea las tablas si la base está
vacía (`config.InicializadorBaseDatos`) y aplica `database/migracion_cuentas.sql`. Los datos viven
en el volumen `datos_postgres`: **no se borran** al recargar, reiniciar ni actualizar.

## 1. Servidor de la oficina (Proxmox)

1. En Proxmox crea una **VM** o un **contenedor LXC** con Debian 12 o Ubuntu 24.04
   (2 GB de RAM y 10 GB de disco bastan). Si es LXC, en *Options → Features* activa **nesting** y **keyctl** (Docker los necesita).
2. Entra por consola o SSH y copia el proyecto:
   ```
   git clone https://github.com/CahuanaSnayder/sistema-reservas-hotel.git
   cd sistema-reservas-hotel
   git checkout <rama-publicada>
   ```
3. Instala Docker: `sudo sh despliegue/instalar-docker.sh`
4. Configura: `cp despliegue/.env.ejemplo .env` y edita `.env` (`nano .env`).
5. Elige cómo se llega desde internet:
   - **Con IP pública + DuckDNS** (el router de la oficina reenvía los puertos 80 y 443 a la VM):
     crea el subdominio en <https://www.duckdns.org>, completa `DOMINIO`, `APP_URL`, `DUCKDNS_SUBDOMINIO`
     y `DUCKDNS_TOKEN`, y ejecuta `docker compose --profile duckdns up -d --build`.
     Caddy obtiene el certificado HTTPS solo y el servicio `duckdns` mantiene la IP actualizada.
   - **Sin IP pública / sin abrir puertos**: `docker compose --profile tunel up -d --build app db tunel`
     y el enlace sale en `docker compose logs tunel` (`https://…trycloudflare.com`, sin cuenta).
     Pon ese enlace en `APP_URL` y en los dominios autorizados de Firebase. Cambia si se reinicia el túnel.
6. Ver registros: `docker compose logs -f app` · Actualizar: `git pull && docker compose up -d --build`.

## 2. Google y cuentas de clientes (Firebase Authentication)

1. <https://console.firebase.google.com> → **Agregar proyecto** (Google Analytics no es necesario).
2. **Build → Authentication → Comenzar →** habilita **Google** y **Correo electrónico/contraseña**.
3. **Authentication → Settings → Authorized domains →** agrega el dominio del servidor (el de `DOMINIO`).
4. **Configuración del proyecto (⚙) → Tus apps → Web (`</>`)**, registra la app y copia la configuración.
5. En el archivo `.env` del servidor completa:

| Variable | Valor de la configuración de Firebase |
|---|---|
| `FIREBASE_API_KEY` | `apiKey` |
| `FIREBASE_AUTH_DOMAIN` | `authDomain` |
| `FIREBASE_PROJECT_ID` | `projectId` |
| `FIREBASE_APP_ID` | `appId` |

Estos valores son públicos por diseño de Firebase; la seguridad está en que el servidor verifica la
firma de cada token con las claves de Google (`api.seguridad.VerificadorFirebase`).

- **Clientes:** botón **Mi cuenta** en la web: Google o correo/contraseña. Firebase confirma el correo y
  envía el enlace para restablecer la contraseña.
- **Personal:** **Continuar con Google** en `/admin` funciona solo si el ADMIN registró ese correo en
  **Usuarios**. Si la cuenta tiene 2FA, también se pide el código.

## 3. Correos del sistema (Brevo, opcional)

Se usan para "Olvidé mi contraseña" del personal y para avisar al huésped cuando cambia su reserva.
Sin esta configuración los correos se escriben en los registros (modo consola).

1. Crea una cuenta gratuita en <https://www.brevo.com> (300 correos al día).
2. **Senders → Add a sender:** tu Gmail (lo verifica con un correo).
3. **SMTP & API → API Keys → Generate.**
4. En `.env`: `BREVO_API_KEY` = la clave, `CORREO_REMITENTE` = el Gmail verificado.

Se usa la API HTTPS de Brevo y no SMTP porque muchos proveedores y redes bloquean los puertos SMTP.

## Alternativa: Railway o Render

El mismo `Dockerfile` sirve en Railway o Render: crear un PostgreSQL, poner `DATABASE_URL`, `COOKIE_SEGURA=true` y las variables de arriba.

## 4. Verificación en dos pasos (obligatoria para el personal)

Es obligatoria para todas las cuentas del personal (`DOS_PASOS_OBLIGATORIO=true`, valor por defecto).
En el primer ingreso, después de cambiar la contraseña inicial, el sistema muestra un QR: se escanea con
Google Authenticator o Microsoft Authenticator y se escribe el código. Hasta hacerlo, el servidor no
permite ninguna otra operación. Si alguien pierde el celular, el ADMIN le reinicia el 2FA desde
**Usuarios** y en su siguiente ingreso lo vuelve a configurar.

## 5. Ruta secreta del panel

Con `PANEL_RUTA` (por ejemplo `acceso-7f3k9q`) el panel queda en `https://<dominio>/acceso-7f3k9q/` y
`/admin` responde 404, así los robots que prueban `/admin` en todos los sitios no encuentran el login.
Los intentos de abrir `/admin` quedan en el registro. La web pública no enlaza al panel.
Es una capa adicional: la seguridad real está en la contraseña, la verificación en dos pasos, los
roles y el bloqueo por intentos.

## Ejecutar en local

```
mvn package
java -jar target/sistema-reservas-hotel-1.0.0.jar
```

Con PostgreSQL local (`postgres`/`admin` por defecto, o `DB_URL`, `DB_USER`, `DB_PASSWORD`).
Sin las variables de Firebase los botones de Google no aparecen; el resto funciona igual.
