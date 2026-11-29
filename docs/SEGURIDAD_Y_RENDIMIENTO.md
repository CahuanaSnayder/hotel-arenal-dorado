# Seguridad y rendimiento — Hotel Arenal Dorado

Este documento resume las medidas de seguridad y las optimizaciones del sistema, con la clase donde está cada una y cómo se comprobó.

## 1. Seguridad

### 1.1 Autenticación

| Medida | Dónde | Qué protege |
|---|---|---|
| Contraseñas con hash **PBKDF2-HMAC-SHA256** (120 000 iteraciones y sal aleatoria) | `util.PasswordUtil` | Aunque roben la base de datos, no se pueden leer las contraseñas. |
| **Bloqueo por fuerza bruta**: 5 intentos fallidos bloquean 5 minutos | `security.LimitadorIntentos`, `service.AuthService` | Probar contraseñas una tras otra. El bloqueo se aplica a la combinación usuario + IP (o usuario + "escritorio" en Swing). |
| **Mensaje genérico** ("Usuario o contraseña incorrectos") | `AuthService` | No revela si el usuario existe. |
| **Mismo tiempo de respuesta** exista o no el usuario | `AuthService` (verifica contra un hash ficticio) | Descubrir usuarios midiendo cuánto tarda la respuesta. |
| **Nueva sesión en cada login** (invalida la anterior) | `AuthRestController` | Fijación de sesión. |
| Cookie de sesión `HttpOnly`, `SameSite=Strict`, solo por cookie (nunca en la URL), expira a los 30 min | `application.properties` | Robo de la sesión por JavaScript, por la URL o desde otro sitio. |
| Registro (log) de logins correctos, fallidos y bloqueados, limpiando saltos de línea | `AuthRestController` | Auditoría, y evita que alguien escriba líneas falsas en el log. |

### 1.2 Autorización: roles y permisos

Cada usuario tiene un rol. Todos los roles pueden **consultar**; para **modificar** depende del módulo:

| Rol | Puede modificar | Usuario de prueba |
|---|---|---|
| `ADMIN` | Todo | `admin` |
| `RECEPCION` | Huéspedes y reservas (check-in, check-out, consumos) | `recepcion` |
| `GERENCIA` | Habitaciones y servicios (precios) | `gerencia` |
| `CONSULTA` | Nada (solo lectura) | `docente` |

- La regla está escrita **una sola vez** en `security.Permisos` y la usan las dos interfaces:
  - **Web:** `api.seguridad.SesionInterceptor` responde **403** si el rol no puede modificar el módulo de la ruta.
  - **Swing:** `ControladorBase.modificar(...)` bloquea la operación y muestra el mensaje.
- El panel web oculta los botones que el rol no puede usar, pero la protección real está en el servidor. Si alguien llama a la API directamente, recibe 403.
- Un rol desconocido en la base se trata como `CONSULTA` (mínimo privilegio).

### 1.3 Protección de la web

| Medida | Dónde | Qué protege |
|---|---|---|
| **Content-Security-Policy** estricta (`script-src 'self'`, sin scripts ni estilos en línea) | `api.seguridad.FiltroSeguridad` | XSS: aunque se lograra inyectar HTML, el navegador no ejecuta scripts externos. |
| Todo el texto se inserta con `textContent`, nunca con `innerHTML` | `static/admin/js/ui.js`, `static/js/sitio.js` | XSS. |
| **Protección CSRF**: toda petición que modifica datos exige la cabecera `X-Requested-With` y el mismo origen | `FiltroSeguridad` | Que otro sitio haga acciones con la sesión del usuario. |
| `X-Frame-Options: DENY` y `frame-ancestors 'none'` | `FiltroSeguridad` | Clickjacking (meter el sitio dentro de un iframe). |
| `X-Content-Type-Options`, `Referrer-Policy`, `Permissions-Policy`, `Cross-Origin-Opener-Policy` | `FiltroSeguridad` | Varios ataques del navegador. |
| `Cache-Control: no-store` en la API | `FiltroSeguridad` | Que datos de huéspedes queden guardados en el navegador. |
| Errores sin detalles internos (sin stack traces) | `ManejadorErrores`, `application.properties` | Filtrar información útil para un atacante. |

### 1.4 API pública (reservas en línea, sin login)

| Medida | Dónde |
|---|---|
| Solo expone habitaciones, servicios y disponibilidad. **Nunca** huéspedes ni reservas. | `api.rest.PublicoRestController` |
| **Límite por IP**: 60 consultas por minuto y 5 reservas cada 10 minutos (luego responde 429) | `PublicoRestController` + `LimitadorIntentos` |
| **Trampa para bots**: un campo oculto que un humano deja vacío | `index.html` + `PublicoRestController` |
| **Validación en el servidor**: fechas no pasadas, como máximo 1 año de anticipación, estadía máxima de 30 noches, de 1 a 8 huéspedes y capacidad de la habitación | `service.ReservaOnlineService` |
| No se puede reservar a nombre de otra persona: si el documento ya existe, el correo debe coincidir | `ReservaOnlineService` |
| La reserva queda **PENDIENTE**: el personal confirma y cobra desde el panel | `ReservaOnlineService` |

### 1.5 Base de datos

- **Inyección SQL imposible**: todas las consultas usan `PreparedStatement` con parámetros, centralizado en `dao.DaoBase`. Ningún texto del usuario se concatena en el SQL.
- **Sin doble reserva**: `ReservaDAO.registrar` bloquea la fila de la habitación (`SELECT … FOR UPDATE`) dentro de una transacción, verifica que siga libre e inserta. Probado con 10 reservas simultáneas de la misma habitación: solo 1 se registra.
- **Restricciones** en la base: `CHECK` de tipos, estados, roles, fechas y montos; `UNIQUE` en documento y correo; claves foráneas.
- **Mínimo privilegio (opcional)**: `database/usuario_bd_aplicacion.sql` crea el rol `hotel_app`, que solo puede leer y escribir las tablas del sistema, en lugar de usar el superusuario `postgres`.

## 2. Rendimiento

| Optimización | Dónde | Resultado |
|---|---|---|
| **Pool de conexiones** (patrón **Object Pool**): reutiliza 10 conexiones en lugar de abrir una por consulta. Usa un Proxy dinámico para que `close()` devuelva la conexión al pool. | `config.PoolConexiones`, `config.ConexionPostgres` | **De 59 ms a 0,2 ms por consulta (unas 290 veces más rápido)**. Medido con `src/test/java/BenchmarkPool.java`. |
| **Disponibilidad en una sola consulta** (`NOT EXISTS`) en lugar de revisar habitación por habitación (problema N+1) | `HabitacionDAO.listarDisponibles` | 1 consulta en vez de N+1. |
| **Índices** para cruces de fechas (índice parcial, solo reservas activas), historial de huésped y consumos | `database/sistema_reservas_hotel.sql`, `database/migracion_seguridad.sql` | Las búsquedas no recorren toda la tabla. |
| **Compresión gzip** de HTML, CSS, JS y JSON | `application.properties` | `sitio.js`: de 15 KB a 4,5 KB (−70 %). |
| **Template Method** para el acceso a datos: un solo algoritmo JDBC para todos los DAO | `dao.DaoBase` | Menos código y un solo lugar donde optimizar. |
| Frontend en **módulos ES** y sin librerías externas | `static/admin/js/`, `static/js/sitio.js` | Carga mínima y sin dependencias que actualizar. |

## 3. Cómo comprobarlo en la exposición

1. **Pruebas de lógica** (sin base de datos): ejecutar `PruebasLogica` → incluye roles, bloqueo de login, limitador, calendario de temporadas, reserva en línea y Object Pool.
2. **Benchmark del pool** (con PostgreSQL): ejecutar `BenchmarkPool`.
3. **En el navegador:**
   - Entrar al panel con `docente` → todo se ve, pero no hay botones para modificar.
   - Entrar con `recepcion` → puede gestionar reservas, pero no cambiar precios de habitaciones.
   - Fallar 5 veces la contraseña → el sexto intento muestra "Demasiados intentos fallidos".
   - En la web pública, reservar dos veces la misma habitación y fechas → la segunda se rechaza.
