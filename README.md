# Hotel Arenal Dorado — Sistema de Reservas 🏜️

Proyecto final del curso **Diseño de Patrones**. Sistema de reservas para un hotel en Ica, con tres partes que comparten la misma lógica de negocio y la misma base **PostgreSQL**:

| Parte | Para quién | Dirección / clase |
|---|---|---|
| **Web pública del hotel** | Clientes: ven habitaciones y servicios, consultan disponibilidad y reservan en línea | http://localhost:8080 |
| **Panel de administración web** | Personal del hotel, con permisos por rol | http://localhost:8080/admin |
| **Aplicación de escritorio (Swing)** | Personal del hotel | clase `Main` |

## Patrones aplicados

| Tipo | Patrón | Clase(s) | Uso en el sistema |
|---|---|---|---|
| Creacional | **Singleton** | `config.ConexionPostgres` | Única configuración de conexión a PostgreSQL |
| Creacional | **Object Pool** | `config.PoolConexiones` | Reutiliza las conexiones a la base (cada consulta es unas 290 veces más rápida) |
| Creacional | **Builder** | `ReservaBuilder` | Construye y valida una reserva paso a paso |
| Creacional | **Factory Method** | `ReporteFactory`, `ReporteHuesped`, `ReporteOcupacion` | Crea el reporte solicitado sin que la vista conozca la clase concreta |
| Estructural | **Adapter** | `PasarelaPago`, `PagoExternoAdapter`, `ServicioPagoExterno` | Adapta la pasarela de pagos externa (céntimos) a la interfaz del sistema (soles) |
| Estructural | **Facade** | `ReservaFacade` | API simple para todo el proceso de reserva |
| Estructural | **Proxy** | `PoolConexiones.ConexionPrestada` | Intercepta `close()` para devolver la conexión al pool |
| Comportamiento | **Observer** | `ReservaEventManager`, `AuditoriaReservaObserver`, `NotificacionHuespedObserver` | Auditoría y notificación al huésped en cada evento |
| Comportamiento | **State** | `EstadoReserva` + 5 estados | Pendiente → Confirmada → En curso → Finalizada / Cancelada |
| Comportamiento | **Strategy** | `TarifaStrategy`, `TarifaTemporadaBaja/Regular/Alta`, `CalendarioTemporadas` | Precio del hospedaje según la temporada (−15 %, 0 %, +25 %); en la web, la temporada se elige sola según la fecha |
| Comportamiento | **Template Method** | `dao.DaoBase` y los 6 DAO | Algoritmo único de acceso JDBC; cada DAO solo aporta SQL y mapeo |

También se aplican los principios **SOLID** (repositorios como interfaces e inyección por constructor) y **GRASP** (Information Expert, Creator, Controller). Todos los objetos se arman en un único Composition Root, `config.ContenedorDependencias`, que comparten la versión Swing y la web.

Documentos:
- [docs/SEGURIDAD_Y_RENDIMIENTO.md](docs/SEGURIDAD_Y_RENDIMIENTO.md): medidas de seguridad, optimizaciones y cómo demostrarlas.
- [docs/ANTIPATRONES.md](docs/ANTIPATRONES.md): análisis de antipatrones y su corrección.
- [docs/DESPLIEGUE.md](docs/DESPLIEGUE.md): publicación en internet (Docker en Proxmox, DuckDNS, HTTPS), Firebase y correos.

## Seguridad (resumen)

- **Login:** contraseñas con hash PBKDF2, bloqueo tras 5 intentos fallidos, mensaje genérico y nueva sesión en cada ingreso.
- **Verificación en dos pasos (2FA) obligatoria:** códigos TOTP (RFC 6238) de Google/Microsoft Authenticator. Todo el personal la configura con un QR en su primer ingreso (web y escritorio); hasta hacerlo el servidor rechaza cualquier otra operación. Un código no se puede reutilizar.
- **Ruta secreta del panel:** con `PANEL_RUTA` el panel se publica en una dirección que solo conoce el personal y `/admin` responde 404 (los intentos quedan en el registro); las páginas del panel llevan `noindex`.
- **Restablecer contraseña:** enlace por correo de un solo uso, válido 30 minutos; en la base solo se guarda el hash del token.
- **Google (Firebase Authentication):** los clientes crean su cuenta con Google o correo y ven/cancelan sus reservas; el personal entra con Google solo si el ADMIN registró su correo. El servidor verifica la firma de cada token.
- **Usuarios:** el ADMIN crea cuentas, asigna roles y correos, y puede quitar el 2FA a quien perdió su celular.
- **Roles:** `ADMIN`, `GERENCIA`, `RECEPCION`, `SERVICIOS` (encargado de servicios) y `CONSULTA`. El servidor valida cada operación con `security.Permisos`, y el panel oculta lo que el rol no puede hacer.
- **Web:** Content-Security-Policy, protección CSRF, anti-clickjacking, cookies `HttpOnly` y `SameSite=Strict`, y errores sin detalles internos.
- **API pública:** límite de peticiones por IP, trampa para bots, validación completa en el servidor, y no expone datos de huéspedes.
- **Base de datos:** solo consultas parametrizadas (sin inyección SQL), reservas atómicas (sin doble reserva), restricciones `CHECK` y script opcional de usuario con mínimo privilegio.

## Arquitectura

```
web pública (HTML/JS) ──→ api/publico ─┐
panel web (HTML/JS) ────→ api (rol) ───┼→ service / ReservaFacade → repository → dao (DaoBase) → PoolConexiones → PostgreSQL
Swing (view) ───────────→ controller ──┘        ↘ patterns (builder, factory, adapter, observer, state, strategy)
                     security.Permisos: misma matriz de permisos para web y Swing
```

### API REST

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/publico/habitaciones` · `/api/publico/servicios` | Público | Catálogo de la web |
| GET | `/api/publico/disponibilidad?ingreso=&salida=&huespedes=` | Público | Habitaciones libres con precio total |
| POST | `/api/publico/reservas` | Público | Reserva en línea (queda PENDIENTE) |
| POST | `/api/auth/login` · `/api/auth/logout` · GET `/api/auth/sesion` | Público | Sesión del personal |
| GET, POST, PUT, DELETE | `/api/huespedes[/{id}]` | Modifican: ADMIN, RECEPCION | Huéspedes |
| GET, POST, PUT, DELETE | `/api/habitaciones[/{id}]` | Modifican: ADMIN, GERENCIA | Habitaciones (`/tipos` lista los tipos) |
| GET, POST, PUT, DELETE | `/api/servicios[/{id}]` | Modifican: ADMIN, GERENCIA | Servicios adicionales |
| GET, POST | `/api/reservas` | Modifican: ADMIN, RECEPCION | Reservas (`/temporadas` lista las temporadas) |
| POST | `/api/reservas/{id}/confirmar` · `check-in` · `check-out` · `cancelar` | Modifican: ADMIN, RECEPCION | Ciclo de vida (patrón State) |
| GET, POST, DELETE | `/api/reservas/{id}/consumos` · `/api/consumos/{id}` | Modifican: ADMIN, RECEPCION, SERVICIOS | Consumos de servicios |
| GET | `/api/reportes/huesped/{id}` · `/api/reportes/ocupacion` | Personal | Reportes (Factory Method) |
| POST | `/api/auth/codigo` · `/api/auth/google` · `/api/auth/olvide` · `/api/auth/restablecer` | Público | 2FA, Google y restablecer contraseña |
| GET, POST | `/api/cuenta[/contrasena · /dos-pasos/...]` | Personal | Su propia contraseña y 2FA |
| GET, POST, PUT, DELETE | `/api/usuarios[/{id}]` | Solo ADMIN | Cuentas del personal |
| GET, POST | `/api/cliente/sesion` · `/reservas` · `/reservas/{id}/cancelar` | Cliente (Firebase) | Cuenta del cliente en la web |

Todas las consultas (GET) del panel están permitidas a cualquier rol con sesión iniciada.

## Cómo ejecutar

1. Crear la base de datos en PostgreSQL:
   ```sql
   CREATE DATABASE sistema_reservas_hotel;
   ```
2. Ejecutar `database/sistema_reservas_hotel.sql` sobre esa base.
   Si la base ya existía con una versión anterior, ejecutar en su lugar `database/migracion_seguridad.sql` y luego `database/usuarios.sql`.
3. Las credenciales de PostgreSQL por defecto son `postgres` / `admin`. Se pueden cambiar con `-Ddb.url`, `-Ddb.user` y `-Ddb.password`, o con las variables `DB_URL`, `DB_USER` y `DB_PASSWORD`. El tamaño del pool se ajusta con `DB_POOL` (10 por defecto).
4. Ejecutar:
   - `Main` para la versión de escritorio, o
   - `api.WebApplication` para la versión web y abrir **http://localhost:8080** (panel en **/admin**).

   Desde la consola, después de `mvn package`:
   ```
   java "-Djdk.net.unixdomain.tmpdir=C:\Users\Public" -jar target/sistema-reservas-hotel-1.0.0.jar
   ```
   (La opción `-Djdk.net.unixdomain.tmpdir` solo es necesaria con Java 26 en Windows.)

## Usuarios

Cuentas creadas por `database/sistema_reservas_hotel.sql`. Para agregarlas a una base que ya existe, ejecutar `database/usuarios.sql`.

| Usuario | Rol |
|---|---|
| `admin` | ADMIN: puede modificar todo |
| `recepcion` | RECEPCION: huéspedes, reservas, check-in, check-out y consumos |
| `servicios` | SERVICIOS (encargado de servicios): registra y retira los consumos de las reservas; ve todo lo demás. El ADMIN la crea desde **Usuarios** |
| `gerencia` | GERENCIA: habitaciones, servicios y precios |
| `docente` | CONSULTA: ve todo el sistema sin poder modificarlo |

Las contraseñas iniciales las entrega el responsable del sistema y **no se publican**. Por seguridad:

- **Cambio obligatorio:** una cuenta con la contraseña inicial, con una contraseña débil o creada por el
  ADMIN debe elegir una nueva en su primer ingreso (web y escritorio). Hasta hacerlo, el servidor
  rechaza cualquier otra operación (403).
- **Política:** mínimo 8 caracteres, letras y números, sin el nombre de usuario, distinta de la actual
  y fuera de una lista de contraseñas conocidas.
- En **Usuarios** el ADMIN ve qué cuentas aún deben cambiar su contraseña.

Para cambiar el rol de un usuario: `UPDATE usuarios SET rol = 'ADMIN' WHERE usuario = 'docente';`

## Pruebas

- `src/test/java/PruebasLogica.java`: valida los patrones, las tarifas, el flujo completo de una reserva, los roles, el bloqueo del login, el limitador de peticiones, la reserva en línea y el Object Pool, usando repositorios en memoria (no requiere PostgreSQL). Se ejecuta como clase `main`.
- `src/test/java/BenchmarkPool.java`: mide la mejora del pool de conexiones contra PostgreSQL real.
