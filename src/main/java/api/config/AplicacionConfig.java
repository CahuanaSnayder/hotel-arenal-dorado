package api.config;

import api.seguridad.VerificadorFirebase;
import config.ConexionPostgres;
import config.ContenedorDependencias;
import config.InicializadorBaseDatos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import patterns.creational.factory.ReporteFactory;
import patterns.structural.facade.ReservaFacade;
import service.AuthService;
import service.CuentaService;
import service.RestablecimientoService;
import service.UsuarioService;
import service.HabitacionService;
import service.HuespedService;
import service.ReservaOnlineService;
import service.ServicioHotelService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración de Spring para la versión web. No arma objetos por su cuenta:
 * reutiliza el mismo ContenedorDependencias que la versión Swing y solo publica
 * sus piezas como beans para inyectarlas en los controladores REST.
 */
@Configuration
public class AplicacionConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AplicacionConfig.class);

    @Bean
    ContenedorDependencias contenedorDependencias() {
        ConexionPostgres conexion = ConexionPostgres.getInstancia();
        try {
            new InicializadorBaseDatos(conexion).preparar(); // crea o actualiza las tablas al iniciar
        } catch (RuntimeException e) {
            LOG.error("No se pudo preparar la base de datos: {} Causa: {}", e.getMessage(),
                    e.getCause() != null ? e.getCause().getMessage() : "-");
        }
        return ContenedorDependencias.postgres(conexion);
    }

    @Bean AuthService authService(ContenedorDependencias c) { return c.authService(); }
    @Bean HuespedService huespedService(ContenedorDependencias c) { return c.huespedService(); }
    @Bean HabitacionService habitacionService(ContenedorDependencias c) { return c.habitacionService(); }
    @Bean ServicioHotelService servicioHotelService(ContenedorDependencias c) { return c.servicioHotelService(); }
    @Bean ReservaFacade reservaFacade(ContenedorDependencias c) { return c.reservaFacade(); }
    @Bean ReporteFactory reporteFactory(ContenedorDependencias c) { return c.reporteFactory(); }
    @Bean ReservaOnlineService reservaOnlineService(ContenedorDependencias c) { return c.reservaOnlineService(); }
    @Bean VerificadorFirebase verificadorFirebase() { return VerificadorFirebase.desdeEntorno(); }
    @Bean CuentaService cuentaService(ContenedorDependencias c) { return c.cuentaService(); }
    @Bean RestablecimientoService restablecimientoService(ContenedorDependencias c) { return c.restablecimientoService(); }
    @Bean UsuarioService usuarioService(ContenedorDependencias c) { return c.usuarioService(); }
}
