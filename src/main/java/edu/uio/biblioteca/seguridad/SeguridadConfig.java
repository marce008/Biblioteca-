package edu.uio.biblioteca.seguridad;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.Arrays;
import java.util.List;

/**
 * Registra los filtros de la aplicación, en este orden:
 * 1) CORS (responde los preflight del navegador, también para /ws), 2) JWT para /api/v1/**.
 */
@Configuration
public class SeguridadConfig {

    @Bean
    public FilterRegistrationBean<CorsFilter> filtroCors(@Value("${biblioteca.cors.origenes}") String origenes) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(Arrays.stream(origenes.split(",")).map(String::trim).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "SOAPAction"));
        // El front lee el total de la paginación, la ubicación del recurso creado y el motivo de un 401.
        cors.setExposedHeaders(List.of("X-Total-Count", "Location", JwtFiltro.CABECERA_SESION));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", cors);
        FilterRegistrationBean<CorsFilter> registro = new FilterRegistrationBean<>(new CorsFilter(fuente));
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registro;
    }

    @Bean
    public FilterRegistrationBean<JwtFiltro> filtroJwt(JwtService jwtService, SesionesActivas sesiones) {
        FilterRegistrationBean<JwtFiltro> registro = new FilterRegistrationBean<>(new JwtFiltro(jwtService, sesiones));
        registro.addUrlPatterns("/api/*");
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registro;
    }
}
