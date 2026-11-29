package api.config;

import config.ConexionPostgres;
import config.ContenedorDependencias;
import patterns.creational.factory.ReporteFactory;
import patterns.structural.facade.ReservaFacade;
import service.AuthService;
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

    @Bean
    ContenedorDependencias contenedorDependencias() {
        return ContenedorDependencias.postgres(ConexionPostgres.getInstancia());
    }

    @Bean AuthService authService(ContenedorDependencias c) { return c.authService(); }
    @Bean HuespedService huespedService(ContenedorDependencias c) { return c.huespedService(); }
    @Bean HabitacionService habitacionService(ContenedorDependencias c) { return c.habitacionService(); }
    @Bean ServicioHotelService servicioHotelService(ContenedorDependencias c) { return c.servicioHotelService(); }
    @Bean ReservaFacade reservaFacade(ContenedorDependencias c) { return c.reservaFacade(); }
    @Bean ReporteFactory reporteFactory(ContenedorDependencias c) { return c.reporteFactory(); }
    @Bean ReservaOnlineService reservaOnlineService(ContenedorDependencias c) { return c.reservaOnlineService(); }
}
