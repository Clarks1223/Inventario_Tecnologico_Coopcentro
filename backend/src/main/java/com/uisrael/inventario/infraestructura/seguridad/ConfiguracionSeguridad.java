package com.uisrael.inventario.infraestructura.seguridad;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Seguridad de la API: todo /api/** exige una sesion valida (cookie
 * HttpOnly), salvo los endpoints de autenticacion. No se usa la HttpSession de
 * Spring: el estado de la sesion vive en la tabla sesiones_usuario_ti.
 */
@Configuration
@EnableWebSecurity
public class ConfiguracionSeguridad {

	/** Endpoints a los que se llega sin sesion (o con la sesion ya vencida). */
	private static final String[] RUTAS_PUBLICAS = {
			"/api/auth/login",
			"/api/auth/renovar",
			"/api/auth/logout",
			"/api/auth/solicitar-recuperacion",
			"/api/auth/restablecer-contrasena" };

	@Bean
	CookiesSesion cookiesSesion(@Value("${app.auth.cookie.nombre-sesion}") String nombreSesion,
			@Value("${app.auth.cookie.nombre-renovacion}") String nombreRenovacion,
			@Value("${app.auth.cookie.secure}") boolean secure,
			@Value("${app.auth.cookie.same-site}") String sameSite,
			Clock clock) {
		return new CookiesSesion(nombreSesion, nombreRenovacion, secure, sameSite, clock);
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, IAuthUseCase authUseCase, CookiesSesion cookies)
			throws Exception {
		http
				.cors(cors -> { })
				// Las cookies de sesion ya son SameSite; el token CSRF es una segunda barrera.
				// Las rutas publicas quedan fuera porque se llaman antes de tener la cookie XSRF.
				.csrf(csrf -> csrf.spa().ignoringRequestMatchers(RUTAS_PUBLICAS))
				.sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.requestCache(AbstractHttpConfigurer::disable)
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
						.requestMatchers(HttpMethod.POST, RUTAS_PUBLICAS).permitAll()
						.requestMatchers("/error").permitAll()
						.anyRequest().authenticated())
				.exceptionHandling(errores -> errores
						.authenticationEntryPoint((request, response, e) -> responderError(response,
								HttpServletResponse.SC_UNAUTHORIZED, "La sesion ha expirado, vuelva a iniciar sesion"))
						.accessDeniedHandler((request, response, e) -> responderError(response,
								HttpServletResponse.SC_FORBIDDEN, "No tiene permiso para realizar esta accion")))
				.addFilterBefore(new SesionCookieFilter(authUseCase, cookies), UsernamePasswordAuthenticationFilter.class)
				.addFilterAfter(new CsrfCookieFilter(), SesionCookieFilter.class);
		return http.build();
	}

	/**
	 * El navegador llama a /api en el mismo origen y el proxy de Vite reenvia al
	 * backend, pero el Origin original llega igual: estos son los origenes aceptados.
	 */
	@Bean
	CorsConfigurationSource corsConfigurationSource() {
		CorsConfiguration configuracion = new CorsConfiguration();
		configuracion.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*", "http://192.168.*.*:*"));
		configuracion.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
		configuracion.setAllowedHeaders(List.of("*"));
		configuracion.setAllowCredentials(true);
		UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
		fuente.registerCorsConfiguration("/api/**", configuracion);
		return fuente;
	}

	private static void responderError(HttpServletResponse response, int estado, String mensaje)
			throws java.io.IOException {
		response.setStatus(estado);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write("{\"message\":\"" + mensaje + "\"}");
	}

}
