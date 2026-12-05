import config.ConexionPostgres;
import model.ConsumoServicio;
import model.Habitacion;
import model.Huesped;
import model.Reserva;
import model.Servicio;
import patterns.behavioral.observer.ReservaEventManager;
import patterns.behavioral.strategy.TarifaSelector;
import patterns.behavioral.strategy.TarifaTemporadaAlta;
import patterns.behavioral.strategy.TarifaTemporadaBaja;
import patterns.creational.builder.ReservaBuilder;
import patterns.creational.factory.ReporteFactory;
import patterns.creational.factory.ReporteHuesped;
import patterns.creational.factory.ReporteOcupacion;
import patterns.creational.factory.TipoReporte;
import patterns.structural.adapter.PagoExternoAdapter;
import patterns.structural.adapter.ServicioPagoExterno;
import patterns.structural.facade.ReservaFacade;
import repository.ConsumoRepository;
import repository.HabitacionRepository;
import repository.HuespedRepository;
import repository.ReservaRepository;
import repository.ServicioRepository;
import util.PasswordUtil;
import config.PoolConexiones;
import model.Usuario;
import patterns.behavioral.strategy.CalendarioTemporadas;
import repository.TokenRepository;
import repository.UsuarioRepository;
import patterns.structural.adapter.correo.EnviadorCorreo;
import security.Totp;
import service.CuentaService;
import service.RestablecimientoService;
import service.UsuarioService;
import security.LimitadorIntentos;
import security.Permisos;
import security.Permisos.Modulo;
import security.Rol;
import service.AuthService;
import service.HuespedService;
import service.ReservaOnlineService;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicInteger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pruebas sin dependencias externas (repositorios en memoria) para validar la lógica principal. */
public class PruebasLogica {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 1);

    public static void main(String[] args) {
        probarSingleton();
        probarStrategy();
        probarBuilder();
        probarAdapter();
        probarEstados();
        probarObserver();
        probarFlujoCompleto();
        probarCruceDeFechas();
        probarReportes();
        probarContrasenas();
        probarPermisos();
        probarLimitador();
        probarBloqueoLogin();
        probarCalendario();
        probarReservaOnline();
        probarPoolConexiones();
        probarDosPasos();
        probarRestablecimiento();
        probarAdministracionUsuarios();
        probarCambioObligatorio();
        probarRutaPanel();
        probarPasosObligatorios();
        probarCuentaCliente();
        probarConfiguracionNube();
        System.out.println("PRUEBAS OK: Singleton, Builder, Factory Method, Adapter, Facade, "
                + "Observer, State, Strategy, Object Pool, Template Method, GRASP, seguridad, 2FA, "
                + "restablecimiento de contraseña y validaciones.");
    }

    private static void probarSingleton() {
        verificar(ConexionPostgres.getInstancia() == ConexionPostgres.getInstancia(),
                "Singleton debe devolver siempre la misma instancia.");
    }

    private static void probarStrategy() {
        BigDecimal precio = new BigDecimal("200.00");
        verificar(new TarifaTemporadaBaja().calcular(precio, 2).compareTo(new BigDecimal("340.00")) == 0,
                "Temporada baja debe aplicar 15 % de descuento.");
        verificar(new TarifaTemporadaAlta().calcular(precio, 2).compareTo(new BigDecimal("500.00")) == 0,
                "Temporada alta debe aplicar 25 % de recargo.");
        verificar(new TarifaSelector().seleccionar("regular").getTemporada().equals("REGULAR"),
                "El selector debe encontrar la estrategia regular.");
    }

    private static void probarBuilder() {
        Reserva reserva = new ReservaBuilder().paraHuesped(1).enHabitacion(1)
                .desde(HOY).hasta(HOY.plusDays(3)).construir();
        verificar(reserva.calcularNoches() == 3, "La reserva debe calcular 3 noches.");
        verificar("PENDIENTE".equals(reserva.getEstado()), "Una reserva nueva debe estar pendiente.");
        esperarError(() -> new ReservaBuilder().paraHuesped(1).enHabitacion(1)
                .desde(HOY).hasta(HOY).construir(), "El Builder debe rechazar fechas inválidas.");
    }

    private static void probarAdapter() {
        long[] centimos = {0};
        ServicioPagoExterno externo = new ServicioPagoExterno() {
            @Override
            public String cobrar(String referencia, long montoCentimos, String moneda) {
                centimos[0] = montoCentimos;
                return "TXN-PRUEBA";
            }
        };
        Reserva reserva = new Reserva();
        reserva.setIdReserva(7);
        String codigo = new PagoExternoAdapter(externo).procesarPago(reserva, new BigDecimal("150.50"), "Hospedaje");
        verificar("TXN-PRUEBA".equals(codigo) && centimos[0] == 15050,
                "El Adapter debe convertir soles a céntimos para el proveedor externo.");
    }

    private static void probarEstados() {
        Reserva reserva = new Reserva();
        esperarError(reserva::checkIn, "No se debe hacer check-in sin confirmar.");
        reserva.confirmar();
        verificar(reserva.permiteConsumos(), "Una reserva confirmada admite consumos.");
        reserva.checkIn();
        esperarError(reserva::cancelar, "No se debe cancelar una estadía en curso.");
        reserva.checkOut();
        verificar("FINALIZADA".equals(reserva.getEstado()), "Tras el check-out la reserva queda finalizada.");
        verificar(!reserva.permiteConsumos(), "Una reserva finalizada no admite consumos.");
    }

    private static void probarObserver() {
        ReservaEventManager eventos = new ReservaEventManager();
        int[] llamadas = {0};
        eventos.suscribir((r, e) -> llamadas[0]++);
        eventos.suscribir((r, e) -> { throw new IllegalStateException("fallo simulado"); });
        eventos.suscribir((r, e) -> llamadas[0]++);
        eventos.notificar(new Reserva(), "evento");
        verificar(llamadas[0] == 2, "Un observador con error no debe impedir que los demás se ejecuten.");
    }

    private static void probarFlujoCompleto() {
        Memoria m = new Memoria();
        List<String> pagos = new ArrayList<>();
        ReservaFacade facade = m.facade((reserva, monto, concepto) -> {
            pagos.add(concepto + ":" + monto.toPlainString());
            return "TXN-" + pagos.size();
        });

        Reserva reserva = facade.registrarReserva(1, 1, HOY, HOY.plusDays(2), "ALTA");
        verificar(reserva.getCostoHospedaje().compareTo(new BigDecimal("450.00")) == 0,
                "2 noches x S/ 180 en temporada alta = S/ 450.00");

        esperarError(() -> facade.agregarConsumo(reserva.getIdReserva(), 1, 1),
                "No se deben agregar servicios a una reserva pendiente.");

        facade.confirmarReserva(reserva.getIdReserva());
        facade.registrarCheckIn(reserva.getIdReserva());
        facade.agregarConsumo(reserva.getIdReserva(), 1, 2);
        Reserva actual = facade.buscarReserva(reserva.getIdReserva());
        verificar(actual.getTotal().compareTo(new BigDecimal("520.00")) == 0,
                "Total = 450 de hospedaje + 2 x 35 de desayuno = 520.00");

        facade.registrarCheckOut(reserva.getIdReserva());
        verificar("FINALIZADA".equals(facade.buscarReserva(reserva.getIdReserva()).getEstado()),
                "La reserva debe quedar finalizada.");
        verificar(pagos.equals(List.of("Hospedaje:450.00", "Servicios adicionales:70.00")),
                "Se cobra el hospedaje al confirmar y los servicios al hacer check-out.");
    }

    private static void probarCruceDeFechas() {
        Memoria m = new Memoria();
        ReservaFacade facade = m.facade((r, monto, c) -> "TXN");
        facade.registrarReserva(1, 1, HOY, HOY.plusDays(3), "REGULAR");
        esperarError(() -> facade.registrarReserva(1, 1, HOY.plusDays(2), HOY.plusDays(4), "REGULAR"),
                "No se debe reservar una habitación ocupada en esas fechas.");
        facade.registrarReserva(1, 1, HOY.plusDays(3), HOY.plusDays(5), "REGULAR");
    }

    private static void probarReportes() {
        Memoria m = new Memoria();
        ReporteFactory factory = new ReporteFactory(m.huespedes, m.habitaciones, m.reservas);
        verificar(factory.crear(TipoReporte.HUESPED) instanceof ReporteHuesped,
                "Factory debe crear el reporte de huésped.");
        verificar(factory.crear(TipoReporte.OCUPACION_GENERAL) instanceof ReporteOcupacion,
                "Factory debe crear el reporte de ocupación.");
        verificar(factory.crear(TipoReporte.OCUPACION_GENERAL).generar(null).contains("INGRESOS TOTALES"),
                "El reporte general debe mostrar los ingresos.");
    }

    private static void probarContrasenas() {
        String hash = PasswordUtil.hash("admin");
        verificar(PasswordUtil.esHash(hash) && PasswordUtil.verificar("admin", hash),
                "La contraseña debe verificarse contra su hash PBKDF2.");
        verificar(!PasswordUtil.verificar("otra", hash), "Una contraseña incorrecta no debe validar.");
    }

    // ---------- Seguridad ----------

    private static void probarPermisos() {
        verificar(Permisos.puedeModificar(Rol.ADMIN, Modulo.HABITACIONES), "ADMIN puede modificar todo.");
        verificar(Permisos.puedeModificar(Rol.RECEPCION, Modulo.RESERVAS)
                        && !Permisos.puedeModificar(Rol.RECEPCION, Modulo.HABITACIONES),
                "RECEPCION gestiona reservas pero no cambia habitaciones ni precios.");
        verificar(Permisos.puedeModificar(Rol.GERENCIA, Modulo.SERVICIOS)
                        && !Permisos.puedeModificar(Rol.GERENCIA, Modulo.RESERVAS),
                "GERENCIA gestiona catálogos pero no opera reservas.");
        verificar(Permisos.puedeModificar(Rol.SERVICIOS, Modulo.CONSUMOS)
                        && !Permisos.puedeModificar(Rol.SERVICIOS, Modulo.RESERVAS)
                        && !Permisos.puedeModificar(Rol.SERVICIOS, Modulo.SERVICIOS)
                        && !Permisos.puedeModificar(Rol.SERVICIOS, Modulo.HUESPEDES),
                "El encargado de servicios solo registra y retira consumos (no confirma ni cancela reservas).");
        verificar(Permisos.puedeModificar(Rol.RECEPCION, Modulo.CONSUMOS),
                "Recepción también puede cargar consumos.");
        verificar(Rol.desde("servicios") == Rol.SERVICIOS, "El rol SERVICIOS se lee desde la base de datos.");
        verificar(Permisos.modificables(Rol.CONSULTA).isEmpty(), "CONSULTA no puede modificar nada.");
        verificar(Rol.desde("desconocido") == Rol.CONSULTA, "Un rol desconocido recibe el mínimo de permisos.");
    }

    private static void probarLimitador() {
        RelojManual reloj = new RelojManual();
        LimitadorIntentos limitador = new LimitadorIntentos(3, Duration.ofMinutes(5), reloj);
        verificar(limitador.intentar("ip") && limitador.intentar("ip") && limitador.intentar("ip"),
                "El limitador permite hasta el máximo de intentos.");
        verificar(!limitador.intentar("ip"), "El limitador bloquea al superar el máximo.");
        verificar(limitador.intentar("otra-ip"), "El bloqueo es independiente por clave.");
        reloj.avanzar(Duration.ofMinutes(6));
        verificar(limitador.intentar("ip"), "El bloqueo se levanta al pasar la ventana de tiempo.");
    }

    private static void probarBloqueoLogin() {
        Usuario admin = new Usuario(1, "admin", PasswordUtil.hash("secreta"), Rol.ADMIN);
        UsuariosEnMemoria repo = new UsuariosEnMemoria();
        repo.registrar(admin);
        AuthService auth = new AuthService(repo);
        verificar(auth.iniciarSesion("admin", "secreta", "pc1").getRol() == Rol.ADMIN,
                "El login correcto devuelve el usuario con su rol.");
        for (int i = 0; i < AuthService.MAX_INTENTOS; i++) {
            try {
                auth.iniciarSesion("admin", "mala", "pc1");
            } catch (IllegalArgumentException esperado) {
                // contraseña incorrecta
            }
        }
        try {
            auth.iniciarSesion("admin", "secreta", "pc1");
            throw new AssertionError("Tras 5 fallos el usuario debe quedar bloqueado.");
        } catch (SecurityException esperado) {
            verificar(true, "Tras " + AuthService.MAX_INTENTOS + " fallos se bloquea el login (fuerza bruta).");
        }
        verificar(auth.iniciarSesion("admin", "secreta", "pc2") != null,
                "El bloqueo es por usuario y origen: otra PC no queda bloqueada.");
        esperarError(() -> auth.iniciarSesion("noexiste", "x", "pc3"),
                "Un usuario inexistente recibe el mismo error genérico.");
    }

    private static void probarCalendario() {
        CalendarioTemporadas c = new CalendarioTemporadas();
        verificar("ALTA".equals(c.temporadaPara(LocalDate.of(2027, 2, 10)))
                        && "BAJA".equals(c.temporadaPara(LocalDate.of(2027, 6, 1)))
                        && "REGULAR".equals(c.temporadaPara(LocalDate.of(2027, 4, 1))),
                "El calendario asigna la temporada según el mes de ingreso.");
    }

    private static void probarReservaOnline() {
        Memoria memoria = new Memoria();
        Clock reloj = Clock.fixed(HOY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        ReservaOnlineService online = new ReservaOnlineService(memoria.habitaciones, memoria.huespedes,
                new HuespedService(memoria.huespedes), memoria.facade((r, m, c) -> "OK"),
                new TarifaSelector(), new CalendarioTemporadas(), reloj);

        var disponibilidad = online.consultar(HOY.plusDays(10), HOY.plusDays(12), 2);
        verificar(disponibilidad.noches() == 2 && disponibilidad.opciones().size() == 1,
                "La web pública lista las habitaciones disponibles con su precio.");
        esperarError(() -> online.consultar(HOY.minusDays(1), HOY.plusDays(1), 1),
                "No se aceptan reservas con fecha pasada.");
        esperarError(() -> online.consultar(HOY, HOY.plusDays(40), 1),
                "No se aceptan estadías de más de 30 noches.");
        verificar(online.consultar(HOY, HOY.plusDays(2), 3).opciones().isEmpty(),
                "No se ofrece una habitación con menos capacidad que los huéspedes.");

        Reserva r = online.reservar(new ReservaOnlineService.Solicitud(1, HOY.plusDays(10), HOY.plusDays(12), 2,
                "Ana Torres", "70112233", "ana@correo.com", "999888777"));
        verificar("PENDIENTE".equals(r.getEstado()), "La reserva web queda PENDIENTE hasta que recepción la confirme.");
        esperarError(() -> online.reservar(new ReservaOnlineService.Solicitud(1, HOY.plusDays(20), HOY.plusDays(21), 1,
                        "Intruso", "45879632", "otro@correo.com", "")),
                "Nadie puede reservar a nombre de otro huésped sin su correo registrado.");
    }

    private static void probarPoolConexiones() {
        AtomicInteger fisicas = new AtomicInteger();
        PoolConexiones pool = new PoolConexiones(() -> conexionFalsa(fisicas), 2, 200);
        try {
            for (int i = 0; i < 5; i++) {
                try (Connection c = pool.obtener()) {
                    c.getAutoCommit();
                }
            }
            verificar(fisicas.get() == 1, "Object Pool: 5 consultas seguidas reutilizan 1 sola conexión física.");
            Connection a = pool.obtener();
            Connection b = pool.obtener();
            esperarError(() -> {
                try {
                    pool.obtener();
                } catch (java.sql.SQLException e) {
                    throw new IllegalStateException(e);
                }
            }, "Object Pool: con el pool lleno, la siguiente petición espera y falla de forma controlada.");
            a.close();
            b.close();
            verificar(pool.libres() == 2, "Object Pool: al cerrar, las conexiones vuelven al pool.");
        } catch (java.sql.SQLException e) {
            throw new AssertionError(e);
        }
    }

    /** Conexión de mentira para probar el pool sin PostgreSQL. */
    private static Connection conexionFalsa(AtomicInteger contador) {
        contador.incrementAndGet();
        boolean[] cerrada = {false};
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, metodo, args) -> switch (metodo.getName()) {
                    case "isValid" -> !cerrada[0];
                    case "isClosed" -> cerrada[0];
                    case "getAutoCommit" -> true;
                    case "close" -> { cerrada[0] = true; yield null; }
                    default -> null;
                });
    }

    // ---------- Cuentas: 2FA, restablecer contraseña, usuarios, cliente ----------

    private static void probarDosPasos() {
        // Vector oficial del RFC 6238 (SHA-1, T = 59 s): 94287082 → con 6 dígitos 287082
        String claveRfc = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"; // "12345678901234567890" en Base32
        Totp rfc = new Totp(Clock.fixed(Instant.ofEpochSecond(59), ZoneId.of("UTC")));
        verificar("287082".equals(rfc.codigoActual(claveRfc)), "TOTP coincide con el vector de prueba del RFC 6238.");

        RelojManual reloj = new RelojManual();
        Totp totp = new Totp(reloj);
        UsuariosEnMemoria repo = new UsuariosEnMemoria();
        Usuario u = new Usuario(1, "recepcion", PasswordUtil.hash("Clave2026"), Rol.RECEPCION);
        repo.registrar(u);
        CuentaService cuentas = new CuentaService(repo, totp, false); // 2FA opcional en este escenario
        AuthService auth = new AuthService(repo, new LimitadorIntentos(5, Duration.ofMinutes(5)), totp, false);

        CuentaService.ConfiguracionTotp config = cuentas.prepararTotp(1);
        verificar(config.secreto().length() == 32 && config.uri().startsWith("otpauth://totp/")
                        && config.qr().startsWith("data:image/svg+xml;base64,"),
                "Al activar 2FA se genera una clave de 160 bits y su código QR.");
        verificar(!auth.requiereSegundoFactor(repo.buscarPorId(1)), "Sin confirmar el código, 2FA no queda activo.");
        esperarError(() -> cuentas.activarTotp(1, config.secreto(), "000000"), "Un código incorrecto no activa 2FA.");
        cuentas.activarTotp(1, config.secreto(), totp.codigoActual(config.secreto()));
        verificar(auth.requiereSegundoFactor(repo.buscarPorId(1)), "Con el código correcto, 2FA queda activo.");

        reloj.avanzar(Duration.ofSeconds(30));
        String codigo = totp.codigoActual(config.secreto());
        auth.verificarSegundoFactor(u, codigo, "pc1");
        verificar(true, "El código vigente de la app permite completar el inicio de sesión.");
        esperarError(() -> auth.verificarSegundoFactor(u, codigo, "pc1"), "El mismo código no se puede usar dos veces.");
        reloj.avanzar(Duration.ofMinutes(5));
        esperarError(() -> auth.verificarSegundoFactor(u, codigo, "pc1"), "Un código vencido se rechaza.");
        esperarError(() -> cuentas.desactivarTotp(1, "otra"), "Desactivar 2FA exige la contraseña correcta.");
        cuentas.desactivarTotp(1, "Clave2026");
        verificar(!auth.requiereSegundoFactor(repo.buscarPorId(1)), "Con la contraseña, 2FA se desactiva.");

        // 2FA obligatoria (configuración por defecto en producción)
        CuentaService obligatoria = new CuentaService(repo, totp, true);
        AuthService authObligatoria = new AuthService(repo, new LimitadorIntentos(5, Duration.ofMinutes(5)), totp, true);
        verificar(authObligatoria.debeConfigurarDosPasos(repo.buscarPorId(1)),
                "Con 2FA obligatoria, quien no la tiene debe configurarla antes de usar el sistema.");
        CuentaService.ConfiguracionTotp nueva = obligatoria.prepararTotp(1);
        obligatoria.activarTotp(1, nueva.secreto(), totp.codigoActual(nueva.secreto()));
        verificar(!authObligatoria.debeConfigurarDosPasos(repo.buscarPorId(1)),
                "Una vez configurada, ya no se pide configurarla.");
        esperarError(() -> obligatoria.desactivarTotp(1, "Clave2026"),
                "Si es obligatoria, el usuario no puede desactivarla.");
        java.awt.image.BufferedImage qr = security.CodigoQr.comoImagen(nueva.uri(), 4);
        verificar(qr.getWidth() > 100 && qr.getWidth() == qr.getHeight(),
                "La app de escritorio puede mostrar el QR como imagen.");
    }

    private static void probarRutaPanel() {
        verificar("admin".equals(config.RutaPanel.desde(null)) && "admin".equals(config.RutaPanel.desde(" ")),
                "Sin PANEL_RUTA el panel sigue en /admin/.");
        verificar("acceso-7f3k9q".equals(config.RutaPanel.desde("/acceso-7f3k9q/")),
                "PANEL_RUTA se normaliza sin barras.");
        esperarError(() -> config.RutaPanel.desde("abc"), "Una ruta secreta demasiado corta se rechaza.");
        esperarError(() -> config.RutaPanel.desde("../etc"), "Una ruta con caracteres no permitidos se rechaza.");
        esperarError(() -> config.RutaPanel.desde("api"), "La ruta secreta no puede ser la de la API.");
    }

    private static void probarPasosObligatorios() {
        verificar(security.PasosObligatorios.bloqueo(true, true, "/api/cuenta/contrasena") == null,
                "Con contraseña inicial y sin 2FA, primero se permite cambiar la contraseña.");
        verificar(security.PasosObligatorios.bloqueo(true, true, "/api/cuenta/dos-pasos/preparar") != null,
                "La 2FA se configura después de cambiar la contraseña.");
        verificar(security.PasosObligatorios.bloqueo(false, true, "/api/cuenta/dos-pasos/activar") == null
                        && security.PasosObligatorios.bloqueo(false, true, "/api/reservas") != null,
                "Sin 2FA solo se permite configurarla.");
        verificar(security.PasosObligatorios.bloqueo(true, false, "/api/reservas") != null
                        && security.PasosObligatorios.bloqueo(false, false, "/api/reservas") == null,
                "Con los pasos completos se usa el sistema con normalidad.");
    }

    private static void probarRestablecimiento() {
        UsuariosEnMemoria repo = new UsuariosEnMemoria();
        Usuario u = new Usuario(1, "gerencia", PasswordUtil.hash("Antigua2026"), Rol.GERENCIA);
        u.setEmail("gerencia@hotel.pe");
        repo.registrar(u);
        TokensEnMemoria tokens = new TokensEnMemoria();
        List<String> enviados = new ArrayList<>();
        EnviadorCorreo correo = new EnviadorCorreo() {
            public void enviar(String para, String nombre, String asunto, String texto) { enviados.add(para + "|" + texto); }
            public boolean esReal() { return true; }
        };
        RelojManual reloj = new RelojManual();
        RestablecimientoService servicio = new RestablecimientoService(repo, tokens, correo, "https://hotel.pe", reloj);

        String respuestaExiste = servicio.solicitar("gerencia");
        String respuestaNoExiste = servicio.solicitar("nadie@correo.com");
        verificar(respuestaExiste.equals(respuestaNoExiste),
                "La respuesta es igual exista o no la cuenta (no revela usuarios).");
        verificar(enviados.size() == 1 && enviados.get(0).startsWith("gerencia@hotel.pe|"),
                "Solo se envía correo a la cuenta que existe.");
        String token = enviados.get(0).replaceAll("(?s).*#restablecer=([A-Za-z0-9_-]+).*", "$1");
        verificar(!tokens.datos.containsKey(token) && tokens.datos.containsKey(hashSha256(token)),
                "En la base solo se guarda el hash del token, no el token.");
        esperarError(() -> servicio.restablecer(token, "corta"), "La nueva contraseña debe cumplir la política.");
        servicio.restablecer(token, "Nueva2026x");
        verificar(PasswordUtil.verificar("Nueva2026x", repo.buscarPorId(1).getContrasena()),
                "Con el enlace válido se guarda la nueva contraseña (con hash).");
        esperarError(() -> servicio.restablecer(token, "OtraMas2026"), "El enlace sirve una sola vez.");

        servicio.solicitar("gerencia@hotel.pe");
        String token2 = enviados.get(1).replaceAll("(?s).*#restablecer=([A-Za-z0-9_-]+).*", "$1");
        reloj.avanzar(RestablecimientoService.VIGENCIA.plusMinutes(1));
        esperarError(() -> servicio.restablecer(token2, "Vencida2026"), "Un enlace vencido (30 min) se rechaza.");
    }

    private static void probarAdministracionUsuarios() {
        UsuariosEnMemoria repo = new UsuariosEnMemoria();
        UsuarioService usuarios = new UsuarioService(repo);
        Usuario admin = usuarios.registrar("admin", "admin@hotel.pe", "ADMIN", "Dunas2026x");
        Usuario nuevo = usuarios.registrar("maria.r", "Maria@Gmail.com", "RECEPCION", "Recepcion1");
        verificar("maria@gmail.com".equals(nuevo.getEmail()), "El correo se guarda normalizado en minúsculas.");
        esperarError(() -> usuarios.registrar("x", null, "ADMIN", "Clave2026"), "Se valida el nombre de usuario.");
        esperarError(() -> usuarios.registrar("pedro", null, "ROOT", "Clave2026"), "Se rechazan roles inexistentes.");
        esperarError(() -> usuarios.registrar("pedro", null, "CONSULTA", "123"), "Se exige una contraseña segura.");
        esperarError(() -> usuarios.actualizar(admin.getIdUsuario(), "admin@hotel.pe", "CONSULTA", admin.getIdUsuario()),
                "El administrador no puede quitarse su propio rol.");
        esperarError(() -> usuarios.eliminar(admin.getIdUsuario(), admin.getIdUsuario()),
                "El administrador no puede eliminar su propia cuenta.");
        AuthService auth = new AuthService(repo);
        verificar(auth.iniciarSesionConCorreo("MARIA@gmail.com").getRol() == Rol.RECEPCION,
                "Con Google entra el personal cuyo correo registró el administrador, con su rol.");
        esperarError(() -> auth.iniciarSesionConCorreo("intruso@gmail.com"),
                "Un correo de Google no registrado no entra al panel.");
    }

    private static void probarCambioObligatorio() {
        UsuariosEnMemoria repo = new UsuariosEnMemoria();
        UsuarioService usuarios = new UsuarioService(repo);
        CuentaService cuentas = new CuentaService(repo);
        AuthService auth = new AuthService(repo);

        Usuario nuevo = usuarios.registrar("lucia", null, "RECEPCION", "Inicial2026");
        verificar(nuevo.isDebeCambiarContrasena(),
                "Una cuenta creada por el administrador debe cambiar la contraseña que él eligió.");
        esperarError(() -> cuentas.cambiarContrasena(nuevo.getIdUsuario(), "Inicial2026", "Inicial2026"),
                "La contraseña nueva no puede ser igual a la actual.");
        esperarError(() -> cuentas.cambiarContrasena(nuevo.getIdUsuario(), "Inicial2026", "Oasis956$"),
                "No se aceptan las contraseñas de ejemplo publicadas.");
        cuentas.cambiarContrasena(nuevo.getIdUsuario(), "Inicial2026", "Medanos2026");
        verificar(!repo.buscarPorId(nuevo.getIdUsuario()).isDebeCambiarContrasena(),
                "Al cambiarla, el usuario ya puede usar el sistema.");

        Usuario debil = new Usuario(0, "admin", util.PasswordUtil.hash("admin"), Rol.ADMIN);
        repo.registrar(debil);
        verificar(auth.iniciarSesion("admin", "admin", "prueba").isDebeCambiarContrasena(),
                "Ingresar con una contraseña débil obliga a cambiarla.");
        verificar(!auth.iniciarSesion("lucia", "Medanos2026", "prueba").isDebeCambiarContrasena(),
                "Con una contraseña segura no se pide el cambio.");
    }

    private static void probarCuentaCliente() {
        Memoria memoria = new Memoria();
        Clock reloj = Clock.fixed(HOY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        ReservaOnlineService online = new ReservaOnlineService(memoria.habitaciones, memoria.huespedes,
                new HuespedService(memoria.huespedes), memoria.facade((r, m, c) -> "OK"),
                new TarifaSelector(), new CalendarioTemporadas(), reloj);
        Reserva r = online.reservar(new ReservaOnlineService.Solicitud(1, HOY.plusDays(5), HOY.plusDays(7), 2,
                "Rosa Quispe", "45879632", "rosa@correo.com", "956321478"));
        verificar(online.reservasDeCliente("ROSA@correo.com").size() == 1,
                "El cliente ve sus reservas a partir de su correo verificado.");
        verificar(online.reservasDeCliente("otro@correo.com").isEmpty(), "Un cliente no ve reservas ajenas.");
        esperarError(() -> online.cancelarDeCliente("otro@correo.com", r.getIdReserva()),
                "Un cliente no puede cancelar reservas de otra persona.");
        online.cancelarDeCliente("rosa@correo.com", r.getIdReserva());
        verificar("CANCELADA".equals(memoria.datosReservas.get(r.getIdReserva()).getEstado()),
                "El cliente puede cancelar su reserva pendiente.");
    }

    private static void probarConfiguracionNube() {
        ConexionPostgres.DatosNube d = ConexionPostgres.DatosNube.desde(
                "postgresql://hotel:cl%40ve+1@db.railway.internal:5432/railway?sslmode=require");
        verificar("jdbc:postgresql://db.railway.internal:5432/railway?sslmode=require".equals(d.url())
                        && "hotel".equals(d.usuario()) && "cl@ve+1".equals(d.clave()),
                "DATABASE_URL de la nube se convierte en URL JDBC, usuario y clave.");
    }

    private static String hashSha256(String texto) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(texto.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Usuarios del personal en memoria. */
    private static final class UsuariosEnMemoria implements UsuarioRepository {
        final Map<Integer, Usuario> datos = new LinkedHashMap<>();

        public Usuario buscarPorUsuario(String u) {
            return datos.values().stream().filter(x -> x.getUsuario().equals(u)).findFirst().orElse(null);
        }
        public Usuario buscarPorId(int id) { return datos.get(id); }
        public Usuario buscarPorEmail(String email) {
            return datos.values().stream().filter(x -> email.equalsIgnoreCase(x.getEmail())).findFirst().orElse(null);
        }
        public List<Usuario> listar() { return new ArrayList<>(datos.values()); }
        public boolean registrar(Usuario u) {
            if (u.getIdUsuario() == 0) {
                u.setIdUsuario(datos.size() + 1);
            }
            datos.put(u.getIdUsuario(), u);
            return true;
        }
        public boolean actualizarDatos(Usuario u) { return datos.put(u.getIdUsuario(), u) != null; }
        public boolean eliminar(int id) { return datos.remove(id) != null; }
        public boolean actualizarContrasena(int id, String hash) {
            datos.get(id).setContrasena(hash);
            datos.get(id).setDebeCambiarContrasena(false);
            return true;
        }
        @Override
        public boolean marcarCambioObligatorio(int id) { datos.get(id).setDebeCambiarContrasena(true); return true; }
        public boolean actualizarTotp(int id, String secreto, boolean activo) {
            datos.get(id).setTotpSecreto(secreto);
            datos.get(id).setTotpActivo(activo);
            return true;
        }
    }

    /** Tokens de restablecimiento en memoria. */
    private static final class TokensEnMemoria implements TokenRepository {
        record Token(int idUsuario, java.time.LocalDateTime expira, boolean usado) { }
        final Map<String, Token> datos = new LinkedHashMap<>();

        public void guardar(int idUsuario, String hash, java.time.LocalDateTime expira) {
            datos.replaceAll((k, t) -> t.idUsuario() == idUsuario ? new Token(idUsuario, t.expira(), true) : t);
            datos.put(hash, new Token(idUsuario, expira, false));
        }
        public Integer canjear(String hash, java.time.LocalDateTime ahora) {
            Token t = datos.get(hash);
            if (t == null || t.usado() || !t.expira().isAfter(ahora)) {
                return null;
            }
            datos.put(hash, new Token(t.idUsuario(), t.expira(), true));
            return t.idUsuario();
        }
    }

    /** Reloj que se puede adelantar a mano en las pruebas. */
    private static final class RelojManual extends Clock {
        private Instant ahora = Instant.parse("2026-11-01T10:00:00Z");

        void avanzar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    // ---------- Utilidades ----------

    private static void verificar(boolean condicion, String mensaje) {
        if (!condicion) {
            throw new AssertionError(mensaje);
        }
        System.out.println("  ✔ " + mensaje);
    }

    private static void esperarError(Runnable accion, String mensaje) {
        try {
            accion.run();
        } catch (RuntimeException esperado) {
            System.out.println("  ✔ " + mensaje);
            return;
        }
        throw new AssertionError(mensaje);
    }

    /** Repositorios en memoria para probar sin PostgreSQL. */
    private static final class Memoria {
        final Map<Integer, Huesped> datosHuespedes = new LinkedHashMap<>();
        final Map<Integer, Habitacion> datosHabitaciones = new LinkedHashMap<>();
        final Map<Integer, Servicio> datosServicios = new LinkedHashMap<>();
        final Map<Integer, Reserva> datosReservas = new LinkedHashMap<>();
        final Map<Integer, ConsumoServicio> datosConsumos = new LinkedHashMap<>();

        Memoria() {
            datosHuespedes.put(1, new Huesped(1, "Rosa Quispe", "45879632", "rosa@correo.com", "956321478"));
            datosHabitaciones.put(1, new Habitacion(1, "201", "DOBLE", 2, new BigDecimal("180.00")));
            datosServicios.put(1, new Servicio(1, "Desayuno buffet", new BigDecimal("35.00")));
        }

        final HuespedRepository huespedes = new HuespedRepository() {
            public boolean registrar(Huesped h) {
                if (h.getIdHuesped() == 0) {
                    h.setIdHuesped(datosHuespedes.size() + 1);
                }
                datosHuespedes.put(h.getIdHuesped(), h);
                return true;
            }
            public Huesped buscarPorDocumento(String doc) {
                return datosHuespedes.values().stream().filter(h -> h.getDocumento().equals(doc)).findFirst().orElse(null);
            }
            public List<Huesped> listar() { return new ArrayList<>(datosHuespedes.values()); }
            public Huesped buscarPorId(int id) { return datosHuespedes.get(id); }
            public boolean actualizar(Huesped h) { return datosHuespedes.put(h.getIdHuesped(), h) != null; }
            public boolean eliminar(int id) { return datosHuespedes.remove(id) != null; }
        };

        final HabitacionRepository habitaciones = new HabitacionRepository() {
            public boolean registrar(Habitacion h) { datosHabitaciones.put(h.getIdHabitacion(), h); return true; }
            public List<Habitacion> listar() { return new ArrayList<>(datosHabitaciones.values()); }
            public Habitacion buscarPorId(int id) { return datosHabitaciones.get(id); }
            public boolean actualizar(Habitacion h) { return datosHabitaciones.put(h.getIdHabitacion(), h) != null; }
            public boolean eliminar(int id) { return datosHabitaciones.remove(id) != null; }
            public List<Habitacion> listarDisponibles(LocalDate ingreso, LocalDate salida, int capacidad) {
                return datosHabitaciones.values().stream()
                        .filter(h -> h.getCapacidad() >= capacidad)
                        .filter(h -> !reservas.existeCruce(h.getIdHabitacion(), ingreso, salida))
                        .toList();
            }
        };

        final ServicioRepository servicios = new ServicioRepository() {
            public boolean registrar(Servicio s) { datosServicios.put(s.getIdServicio(), s); return true; }
            public List<Servicio> listar() { return new ArrayList<>(datosServicios.values()); }
            public Servicio buscarPorId(int id) { return datosServicios.get(id); }
            public boolean actualizar(Servicio s) { return datosServicios.put(s.getIdServicio(), s) != null; }
            public boolean eliminar(int id) { return datosServicios.remove(id) != null; }
        };

        final ReservaRepository reservas = new ReservaRepository() {
            public boolean registrar(Reserva r) {
                if (existeCruce(r.getIdHabitacion(), r.getFechaIngreso(), r.getFechaSalida())) {
                    return false;
                }
                r.setIdReserva(datosReservas.size() + 1);
                datosReservas.put(r.getIdReserva(), r);
                return true;
            }
            public List<Reserva> listar() { return new ArrayList<>(datosReservas.values()); }
            public List<Reserva> listarPorHuesped(int id) {
                return datosReservas.values().stream().filter(r -> r.getIdHuesped() == id).toList();
            }
            public Reserva buscarPorId(int id) { return datosReservas.get(id); }
            public boolean actualizarEstado(Reserva r) { return datosReservas.put(r.getIdReserva(), r) != null; }
            public boolean eliminar(int id) { return datosReservas.remove(id) != null; }
            public boolean existeCruce(int idHab, LocalDate ingreso, LocalDate salida) {
                return datosReservas.values().stream().anyMatch(r -> r.getIdHabitacion() == idHab
                        && List.of("PENDIENTE", "CONFIRMADA", "EN_CURSO").contains(r.getEstado())
                        && r.getFechaIngreso().isBefore(salida) && r.getFechaSalida().isAfter(ingreso));
            }
        };

        final ConsumoRepository consumos = new ConsumoRepository() {
            public List<ConsumoServicio> listarPorReserva(int id) {
                return datosConsumos.values().stream().filter(c -> c.getIdReserva() == id).toList();
            }
            public ConsumoServicio buscarPorId(int id) { return datosConsumos.get(id); }
            public boolean registrarYActualizarTotal(Reserva r, ConsumoServicio c) {
                c.setIdConsumo(datosConsumos.size() + 1);
                datosConsumos.put(c.getIdConsumo(), c);
                r.calcularTotal(listarPorReserva(r.getIdReserva()));
                datosReservas.put(r.getIdReserva(), r);
                return true;
            }
            public boolean eliminarYActualizarTotal(Reserva r, int idConsumo) {
                datosConsumos.remove(idConsumo);
                r.calcularTotal(listarPorReserva(r.getIdReserva()));
                datosReservas.put(r.getIdReserva(), r);
                return true;
            }
        };

        ReservaFacade facade(patterns.structural.adapter.PasarelaPago pasarela) {
            return new ReservaFacade(huespedes, habitaciones, servicios, reservas, consumos,
                    new TarifaSelector(), pasarela, new ReservaEventManager());
        }
    }
}
