package api.config;

import api.seguridad.FiltroRutaPanel;
import api.seguridad.FiltroSeguridad;
import config.RutaPanel;
import jakarta.servlet.DispatcherType;
import api.seguridad.SesionInterceptor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Rutas del sitio:
 * - "/"        → web pública del hotel (static/index.html).
 * - "/admin/"  → panel del personal (static/admin/index.html). Con PANEL_RUTA se publica en una
 *                ruta secreta y "/admin" responde 404 (ver {@link FiltroRutaPanel}).
 * - "/api/publico/**" → API sin sesión para la web pública (con límite de peticiones).
 * - "/api/cliente/**" → cuenta del cliente (Google/Firebase); cada método valida su sesión.
 * - "/api/**"  → API del panel: exige sesión y permisos por rol.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SesionInterceptor())
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/auth/**", "/api/publico/**", "/api/cliente/**");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/admin", "/admin/");
        registry.addViewController("/admin/").setViewName("forward:/admin/index.html");
    }

    @Bean
    FilterRegistrationBean<FiltroSeguridad> filtroSeguridad() {
        FilterRegistrationBean<FiltroSeguridad> registro = new FilterRegistrationBean<>(new FiltroSeguridad());
        registro.addUrlPatterns("/*");
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registro;
    }

    @Bean
    FilterRegistrationBean<FiltroRutaPanel> filtroRutaPanel() {
        FilterRegistrationBean<FiltroRutaPanel> registro = new FilterRegistrationBean<>(new FiltroRutaPanel(RutaPanel.ruta()));
        registro.addUrlPatterns("/*");
        registro.setDispatcherTypes(DispatcherType.REQUEST); // el reenvío interno a /admin/... no se vuelve a filtrar
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return registro;
    }
}
