package config;

import dao.ConsumoDAO;
import dao.HabitacionDAO;
import dao.HuespedDAO;
import dao.ReservaDAO;
import dao.ServicioDAO;
import dao.UsuarioDAO;
import patterns.behavioral.observer.AuditoriaReservaObserver;
import patterns.behavioral.observer.NotificacionHuespedObserver;
import patterns.behavioral.observer.ReservaEventManager;
import patterns.behavioral.strategy.CalendarioTemporadas;
import patterns.behavioral.strategy.TarifaSelector;
import patterns.creational.factory.ReporteFactory;
import patterns.structural.adapter.PagoExternoAdapter;
import patterns.structural.adapter.ServicioPagoExterno;
import patterns.structural.facade.ReservaFacade;
import repository.ConsumoRepository;
import repository.HabitacionRepository;
import repository.HuespedRepository;
import repository.ReservaRepository;
import repository.ServicioRepository;
import repository.UsuarioRepository;
import service.AuthService;
import service.HabitacionService;
import service.HuespedService;
import service.ReservaOnlineService;
import service.ServicioHotelService;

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

    public ContenedorDependencias(UsuarioRepository usuarios,
                                  HuespedRepository huespedes,
                                  HabitacionRepository habitaciones,
                                  ServicioRepository servicios,
                                  ReservaRepository reservas,
                                  ConsumoRepository consumos) {
        ReservaEventManager eventos = new ReservaEventManager();
        eventos.suscribir(new AuditoriaReservaObserver());
        eventos.suscribir(new NotificacionHuespedObserver(huespedes));

        TarifaSelector tarifas = new TarifaSelector();
        this.reservaFacade = new ReservaFacade(huespedes, habitaciones, servicios, reservas, consumos,
                tarifas, new PagoExternoAdapter(new ServicioPagoExterno()), eventos);
        this.authService = new AuthService(usuarios);
        this.huespedService = new HuespedService(huespedes);
        this.habitacionService = new HabitacionService(habitaciones);
        this.servicioHotelService = new ServicioHotelService(servicios);
        this.reporteFactory = new ReporteFactory(huespedes, habitaciones, reservas);
        this.reservaOnlineService = new ReservaOnlineService(habitaciones, huespedes, huespedService,
                reservaFacade, tarifas, new CalendarioTemporadas(), Clock.systemDefaultZone());
    }

    /** Contenedor con los DAO de PostgreSQL; la conexión se inyecta en cada DAO. */
    public static ContenedorDependencias postgres(ConexionPostgres conexion) {
        return new ContenedorDependencias(
                new UsuarioDAO(conexion),
                new HuespedDAO(conexion),
                new HabitacionDAO(conexion),
                new ServicioDAO(conexion),
                new ReservaDAO(conexion),
                new ConsumoDAO(conexion));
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
