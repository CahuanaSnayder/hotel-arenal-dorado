# Análisis de antipatrones — Sistema de Reservas de Hotel

**Curso:** Diseño de Patrones — Sesión 14: Antipatrones de desarrollo de software
**Herramienta de apoyo:** SonarQube for IDE (VS Code), con las reglas configuradas en `.vscode/settings.json`

## 1. Objetivo

Identificar los antipatrones de desarrollo de software presentes en el proyecto. La revisión toma como referencia los vistos en clase: **God Object, Lava Flow, Spaghetti Code y Poltergeist**, además de **Singletonitis** y la **programación de copiar y pegar**. Para cada caso se indica dónde está, por qué se considera un antipatrón y cómo podría corregirse.

## 2. Metodología

1. **Análisis estático con SonarQube for IDE.** Se activaron reglas que por defecto vienen apagadas, para que la herramienta detecte síntomas de cada antipatrón:

   | Antipatrón | Regla Sonar | Umbral configurado |
   |---|---|---|
   | God Object | `java:S1448` — demasiados métodos | 20 métodos |
   | God Object | `java:S1200` — demasiado acoplamiento | 20 clases |
   | God Object | `java:S1820` — demasiados campos | 10 campos |
   | Spaghetti Code | `java:S138` / `javascript:S138` — método muy largo | 40 líneas |
   | Spaghetti Code | `java:S3776` / `javascript:S3776` — complejidad cognitiva | 10 |
   | Lava Flow | `java:S125` (código comentado), `java:S1135` (TODO/FIXME), campos sin uso | — |
   | Copiar y pegar | `java:S1192` — literales duplicados | — |

2. **Revisión manual del código.** Se midieron el tamaño de las clases, el número de métodos y las dependencias, y se buscaron código duplicado, código muerto y clases sin responsabilidad propia.

## 3. Resumen de hallazgos

| # | Antipatrón | Ubicación | Severidad | Estado |
|---|---|---|---|---|
| 1 | God Object | `controller/SistemaController.java` | Media | ✅ Corregido |
| 2 | Poltergeist | `controller/ReservaController.java` | Baja | ✅ Corregido |
| 3 | Lava Flow (código muerto) | `view/MenuPrincipal.java` | Baja | ✅ Corregido |
| 4 | Copiar y pegar | `api/config/AplicacionConfig.java` y `SistemaController` | Media | ✅ Corregido |
| 5 | Copiar y pegar | Los 6 DAO (`dao/*.java`) | Media | ✅ Corregido |
| 6 | Spaghetti Code | `resources/static/app.js` | Baja | ✅ Corregido |
| 7 | Singletonitis (caso límite) | `config/ConexionPostgres.java` y los DAO | Baja | ✅ Corregido |

> La sección 4 describe cada antipatrón **tal como se encontró**. La sección 5 resume cómo se corrigió cada uno.

## 4. Detalle de cada antipatrón

### 4.1 God Object — `SistemaController`

**Evidencia**
- Es la clase más grande del proyecto: 277 líneas y 34 métodos.
- Atiende **todos** los módulos del sistema: autenticación, huéspedes, habitaciones, servicios, reservas, consumos y reportes.
- Su constructor (línea 55) además actúa como *Composition Root*: crea los 6 DAO, los observers, el Facade, los servicios y la fábrica de reportes. En total depende de unas 30 clases.
- Mantiene un estado mutable compartido entre todas las operaciones: `private String ultimoMensaje` (línea 52).
- Se crea de nuevo en cada inicio de sesión: `FrmLogin` (línea 25) hace `new SistemaController()`, y "Cerrar sesión" en `MenuPrincipal` crea un nuevo `FrmLogin`. Cada vez se reconstruye todo el grafo de objetos.

**Por qué es un antipatrón:** una sola clase concentra la funcionalidad de todo el sistema. Cualquier cambio en un módulo obliga a tocarla, y está fuertemente acoplada a casi todo el proyecto.

**Refactorización propuesta**
- Dividirla en un controller por módulo: `AuthController`, `HuespedController`, `HabitacionController`, `ServicioController`, `ReservaController` y `ReporteController`.
- Sacar la creación de objetos a una clase `ContenedorDependencias` que se instancie una sola vez en `Main`.
- Reemplazar `ultimoMensaje` por un objeto de resultado (`Resultado<T>`, con éxito/mensaje/dato) que cada operación devuelva.

### 4.2 Poltergeist — `ReservaController`

**Evidencia:** todos sus métodos solo reenvían la llamada al mismo método de `ReservaFacade`, sin agregar validación, transformación ni lógica:

```java
public boolean checkIn(int idReserva) { return facade.registrarCheckIn(idReserva); }
public boolean cancelar(int idReserva) { return facade.cancelarReserva(idReserva); }
```

**Por qué es un antipatrón:** es una clase "fantasma" con una responsabilidad mínima. Agrega una capa más que hay que recorrer para entender el flujo, sin aportar nada.

**Refactorización propuesta:** eliminarla y que el controller use `ReservaFacade` directamente. El Facade ya cumple el papel de punto de entrada simplificado. La otra opción es darle una responsabilidad real, como convertir los datos de la vista o validar la entrada.

### 4.3 Lava Flow — campo sin uso en `MenuPrincipal`

**Evidencia (detectado por SonarQube):** *"The value of the field MenuPrincipal.controller is not used"* (línea 21).

```java
private transient final SistemaController controller;   // se asigna...
public MenuPrincipal(SistemaController controller, String usuario) {
    this.controller = controller;                          // ...pero nunca se lee
    opciones.add(crearOpcion("Huéspedes", () -> new FrmHuespedes(controller))); // usa el parámetro
```

**Por qué es un antipatrón:** es código que quedó de una versión anterior y que "se solidificó". Nadie sabe si es seguro borrarlo, así que se queda y confunde a quien lee la clase.

**Refactorización propuesta:** eliminar el campo y su asignación.

> No se encontraron otros síntomas de Lava Flow en el proyecto: no hay bloques de código comentado ni `TODO`/`FIXME` pendientes.

### 4.4 Copiar y pegar — configuración duplicada

**Evidencia:** `api/config/AplicacionConfig.java` (versión web con Spring) arma exactamente los mismos objetos que el constructor de `SistemaController` (versión Swing): los mismos DAO, observers, Facade, servicios y fábrica de reportes. El propio comentario de la clase lo reconoce: *"equivalente al constructor de SistemaController"*.

**Por qué es un antipatrón:** si se agrega un observer o se cambia la pasarela de pago, hay que recordar modificar los dos lugares. Si se olvida uno, las dos interfaces se comportan distinto.

**Refactorización propuesta:** crear una sola clase (`ContenedorDependencias`) que arme el grafo de objetos, y que tanto `SistemaController` como `AplicacionConfig` la usen.

### 4.5 Copiar y pegar — bloques JDBC repetidos en los DAO

**Evidencia:** los 6 DAO repiten la misma estructura en **32 bloques** (`ConsumoDAO` 8, `ReservaDAO` 7, `HabitacionDAO` 5, `HuespedDAO` 5, `ServicioDAO` 5, `UsuarioDAO` 2):

```java
try (Connection con = ConexionPostgres.getInstancia().conectar();
     PreparedStatement ps = con.prepareStatement(sql)) {
    ...
} catch (SQLException e) {
    throw new DataAccessException("No se pudo ...", e);
}
```

**Por qué es un antipatrón:** la manera de abrir la conexión, preparar la sentencia y convertir el error está copiada 32 veces. Si cambia (por ejemplo, para agregar un pool de conexiones o un log), hay que editar todos los bloques.

**Refactorización propuesta:** aplicar el patrón **Template Method** con una clase base `JdbcTemplate` (o `DaoBase`) que tenga métodos `consultarLista(sql, parametros, mapeador)`, `consultarUno(...)` y `actualizar(...)`. Cada DAO solo aportaría el SQL y el mapeo de filas.

### 4.6 Spaghetti Code — `app.js`

**Evidencia**
- Todo el frontend web está en un solo archivo de 476 líneas.
- Usa estado global mutable: `let temporizadorToast` (línea 57) y `let reservaSeleccionada` (línea 240).
- `vistaReservas()` (líneas 242–330, unas 90 líneas) mezcla en una sola función las llamadas a la API, la construcción del DOM, el manejo de eventos y las reglas de qué acciones se permiten según el estado.

**Por qué es un antipatrón:** las responsabilidades están entrelazadas, así que un cambio pequeño en la vista de reservas puede romper otra parte del archivo. Las variables globales hacen difícil saber quién modifica el estado.

**Refactorización propuesta:** separar en módulos ES (`api.js`, `ui.js`, `catalogos.js`, `reservas.js`, `reportes.js`), dividir `vistaReservas()` en funciones pequeñas y encapsular el estado dentro del módulo que lo usa.

### 4.7 Singletonitis (caso límite) — `ConexionPostgres`

**Evidencia:** `ConexionPostgres.getInstancia()` se llama **30 veces** desde los DAO y desde `Main`.

**Análisis:** el uso del Singleton está justificado, porque hay una única configuración de conexión. Por eso no se considera un abuso pleno. Sin embargo, los DAO dependen del Singleton de forma oculta (no aparece en su constructor), y eso impide probarlos con otra base de datos o con un doble de prueba.

**Refactorización propuesta:** inyectar la fuente de conexiones por el constructor del DAO (`new HuespedDAO(conexion)`). Así se mantiene una única instancia, pero la dependencia queda explícita.

## 5. Refactorizaciones aplicadas

| # | Antipatrón | Qué se hizo |
|---|---|---|
| 1 | God Object | `SistemaController` pasó de 34 métodos a ser un punto de acceso que solo entrega un controlador por módulo: `AuthController`, `HuespedController`, `HabitacionController`, `ServicioController`, `ReservaController` y `ReporteController`. El manejo de errores común quedó en `ControladorBase`. |
| 2 | Poltergeist | `ReservaController` ya no es un simple reenvío: traduce cada resultado del Facade en un mensaje para la vista (número de reserva, monto cobrado, estado del pago). |
| 3 | Lava Flow | Se eliminaron el campo sin uso de `MenuPrincipal` y otros restos de código muerto (`ReservaBuilder.conId`, `ReservaEventManager.desuscribir`). |
| 4 | Configuración duplicada | Nueva clase `config.ContenedorDependencias` (Composition Root único). Arma una sola vez los DAO, los observers, el Facade, los servicios y la fábrica de reportes. `Main` la crea una vez para Swing, y `AplicacionConfig` de Spring solo publica sus piezas como beans. Además, cerrar sesión en Swing ya no reconstruye todo el grafo de objetos. |
| 5 | Bloques JDBC repetidos | Nueva clase abstracta `dao.DaoBase` con el patrón **Template Method**: `conConexion(...)` define el algoritmo (abrir conexión → ejecutar → cerrar → traducir `SQLException`) y sobre él se construyen `consultarLista`, `consultarUno`, `existe`, `actualizar`, `insertar` y `enTransaccion`. Los mensajes para restricciones UNIQUE y de clave foránea se declaran con `error("...").siDuplicado("...").siReferenciado("...")`. Los 6 DAO ahora solo aportan el SQL, los parámetros y el mapeo de filas; ya no tienen ningún `try/catch` de JDBC. |
| 6 | Spaghetti Code en `app.js` | El archivo de 476 líneas se dividió en módulos ES dentro de `static/js/`: `api.js` (cliente REST), `ui.js` (utilidades de interfaz), `catalogos.js`, `reservas.js`, `reportes.js` y `main.js` (navegación y sesión). `vistaReservas()` se partió en funciones pequeñas (`cargarDatos`, `nuevaReserva`, `botonesDeAccion`, `columnasReservas`, `panelDeConsumos`, …). Las variables globales quedaron encapsuladas en el módulo que las usa, y `api.js` ya no depende de la interfaz: avisa la expiración de la sesión con un callback (`alExpirarSesion`). |
| 7 | Dependencia oculta del Singleton | Cada DAO recibe la conexión por su constructor (`new HuespedDAO(conexion)`). `ConexionPostgres.getInstancia()` solo se llama en los dos puntos de arranque (`Main` y `AplicacionConfig`), en lugar de 30 veces. Se mantiene una única instancia, pero la dependencia ya es explícita. |

## 6. Aspectos positivos

El proyecto ya evita varios antipatrones gracias a los patrones aplicados:
- **Strategy** y **State** eliminan los `if/switch` grandes sobre temporadas y estados de reserva, que son una fuente típica de Spaghetti Code.
- Los **repositorios como interfaces** (DIP) separan la lógica de negocio del acceso a datos.
- El **Facade** concentra el proceso de reserva, de modo que la lógica no queda repartida en las vistas.
- No hay Lava Flow significativo: no hay código comentado ni tareas pendientes abandonadas.

## 7. Conclusión

El sistema no presenta antipatrones graves, pero sí tiene síntomas que conviene corregir antes de que el proyecto crezca. El más importante es el **God Object** en `SistemaController`, que concentra la funcionalidad, el estado y la construcción de objetos. Le siguen la **duplicación de código** (configuración repetida y 32 bloques JDBC copiados). Los demás (Poltergeist, código muerto, Spaghetti en `app.js` y la dependencia oculta del Singleton) son de baja severidad y se corrigen con cambios pequeños. SonarQube for IDE permite detectar varios de estos síntomas de forma automática y continua mientras se programa.

Los siete hallazgos ya fueron corregidos (sección 5). Las refactorizaciones de mayor impacto introdujeron dos patrones nuevos en el proyecto: **Template Method** en `DaoBase` y un **Composition Root** único en `ContenedorDependencias`.
