package config;

import dao.ConsumoDAO;
import dao.HabitacionDAO;
import dao.HuespedDAO;
import dao.ReservaDAO;
import dao.ServicioDAO;
import dao.TokenDAO;
import dao.UsuarioDAO;
import patterns.behavioral.observer.AuditoriaReservaObserver;
import patterns.behavioral.observer.NotificacionHuespedObserver;
import patterns.behavioral.observer.ReservaEventManager;
import patterns.behavioral.strategy.CalendarioTemporadas;
import patterns.behavioral.strategy.TarifaSelector;
import patterns.creational.factory.ReporteFactory;
import patterns.structural.adapter.PagoExternoAdapter;
import patterns.structural.adapter.ServicioPagoExterno;
import patterns.structural.adapter.correo.CorreoBrevoAdapter;
import patterns.structural.adapter.correo.EnviadorCorreo;
import patterns.structural.facade.ReservaFacade;
import repository.ConsumoRepository;
import repository.HabitacionRepository;
import repository.HuespedRepository;
import repository.ReservaRepository;
import repository.ServicioRepository;
import repository.TokenRepository;
import repository.UsuarioRepository;
import service.AuthService;
import service.CuentaService;
import service.HabitacionService;
import service.HuespedService;
import service.ReservaOnlineService;
import service.RestablecimientoService;
import service.ServicioHotelService;
import service.UsuarioService;

import java.time.Clock;

/**
 * Composition Root único del sistema: arma una sola vez el grafo de objetos
 * (DAO, observers, Facade, servicios y fábrica de reportes).
 *
 * Lo usan las dos interfaces: la versión Swing (Main → SistemaController) y la
 * versión web (AplicacionConfig de Spring). Así un cambio, por ejemplo un nuevo
 * observer u otra pasarela de pago, se hace en un solo lugar.
 */
public final class ContenedorDependencias {

    private final AuthService authService;
    private final HuespedService huespedService;
    private final HabitacionService habitacionService;
    private final ServicioHotelService servicioHotelService;
    private final ReservaFacade reservaFacade;
    private final ReporteFactory reporteFactory;
    private final ReservaOnlineService reservaOnlineService;
    private final CuentaService cuentaService;
    private final RestablecimientoService restablecimientoService;
    private final UsuarioService usuarioService;
    private final EnviadorCorreo correo;

    /**
     * @param correo  envío de correos (Adapter: Brevo en la nube, consola en desarrollo).
     * @param urlBase dirección pública del sitio, para los enlaces de los correos.
     */
    public ContenedorDependencias(UsuarioRepository usuarios,
                                  TokenRepository tokens,
                                  HuespedRepository huespedes,
                                  HabitacionRepository habitaciones,
                                  ServicioRepository servicios,
                                  ReservaRepository reservas,
                                  ConsumoRepository consumos,
                                  EnviadorCorreo correo,
                                  String urlBase) {
        this.correo = correo;
        ReservaEventManager eventos = new ReservaEventManager();
        eventos.suscribir(new AuditoriaReservaObserver());
        eventos.suscribir(new NotificacionHuespedObserver(huespedes, correo));

        TarifaSelector tarifas = new TarifaSelector();
        this.reservaFacade = new ReservaFacade(huespedes, habitaciones, servicios, reservas, consumos,
                tarifas, new PagoExternoAdapter(new ServicioPagoExterno()), eventos);
        this.authService = new AuthService(usuarios);
        this.cuentaService = new CuentaService(usuarios);
        this.usuarioService = new UsuarioService(usuarios);
        String sitio = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        this.restablecimientoService = new RestablecimientoService(usuarios, tokens, correo,
                sitio + "/" + RutaPanel.ruta(),
                Clock.systemDefaultZone());
        this.huespedService = new HuespedService(huespedes);
        this.habitacionService = new HabitacionService(habitaciones);
        this.servicioHotelService = new ServicioHotelService(servicios);
        this.reporteFactory = new ReporteFactory(huespedes, habitaciones, reservas);
        this.reservaOnlineService = new ReservaOnlineService(habitaciones, huespedes, huespedService,
                reservaFacade, tarifas, new CalendarioTemporadas(), Clock.systemDefaultZone());
    }

    /**
     * Contenedor con los DAO de PostgreSQL; la conexión se inyecta en cada DAO.
     * El correo y la dirección pública se leen de las variables de entorno (ver docs/DESPLIEGUE.md).
     */
    public static ContenedorDependencias postgres(ConexionPostgres conexion) {
        String urlBase = System.getenv().getOrDefault("APP_URL", "http://localhost:8080");
        return new ContenedorDependencias(
                new UsuarioDAO(conexion),
                new TokenDAO(conexion),
                new HuespedDAO(conexion),
                new HabitacionDAO(conexion),
                new ServicioDAO(conexion),
                new ReservaDAO(conexion),
                new ConsumoDAO(conexion),
                CorreoBrevoAdapter.desdeEntorno(),
                urlBase);
    }

    public CuentaService cuentaService() {
        return cuentaService;
    }

    public RestablecimientoService restablecimientoService() {
        return restablecimientoService;
    }

    public UsuarioService usuarioService() {
        return usuarioService;
    }

    public EnviadorCorreo correo() {
        return correo;
    }

    public AuthService authService() {
        return authService;
    }

    public HuespedService huespedService() {
        return huespedService;
    }

    public HabitacionService habitacionService() {
        return habitacionService;
    }

    public ServicioHotelService servicioHotelService() {
        return servicioHotelService;
    }

    public ReservaFacade reservaFacade() {
        return reservaFacade;
    }

    public ReporteFactory reporteFactory() {
        return reporteFactory;
    }

    public ReservaOnlineService reservaOnlineService() {
        return reservaOnlineService;
    }
}
