package com.uisrael.inventario.infraestructura.seguridad;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import com.uisrael.inventario.dominio.entidades.SesionIniciada;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Escribe y lee las cookies de sesion. Ambas son HttpOnly (JavaScript no puede
 * leerlas) y la de renovacion solo viaja a /api/auth, no en cada peticion.
 */
public class CookiesSesion {

	static final String RUTA_SESION = "/api";
	static final String RUTA_RENOVACION = "/api/auth";

	private final String nombreSesion;
	private final String nombreRenovacion;
	private final boolean secure;
	private final String sameSite;
	private final Clock clock;

	public CookiesSesion(String nombreSesion, String nombreRenovacion, boolean secure, String sameSite, Clock clock) {
		this.nombreSesion = nombreSesion;
		this.nombreRenovacion = nombreRenovacion;
		this.secure = secure;
		this.sameSite = sameSite;
		this.clock = clock;
	}

	public HttpHeaders crear(SesionIniciada sesion) {
		LocalDateTime ahora = LocalDateTime.now(clock);
		HttpHeaders headers = new HttpHeaders();
		headers.add(HttpHeaders.SET_COOKIE, cookie(nombreSesion, sesion.tokenSesion(), RUTA_SESION,
				Duration.between(ahora, sesion.expiraSesion())).toString());
		headers.add(HttpHeaders.SET_COOKIE, cookie(nombreRenovacion, sesion.tokenRenovacion(), RUTA_RENOVACION,
				Duration.between(ahora, sesion.expiraRenovacion())).toString());
		return headers;
	}

	public HttpHeaders borrar() {
		HttpHeaders headers = new HttpHeaders();
		headers.add(HttpHeaders.SET_COOKIE, cookie(nombreSesion, "", RUTA_SESION, Duration.ZERO).toString());
		headers.add(HttpHeaders.SET_COOKIE, cookie(nombreRenovacion, "", RUTA_RENOVACION, Duration.ZERO).toString());
		return headers;
	}

	public Optional<String> leerSesion(HttpServletRequest request) {
		return leer(request, nombreSesion);
	}

	public Optional<String> leerRenovacion(HttpServletRequest request) {
		return leer(request, nombreRenovacion);
	}

	private ResponseCookie cookie(String nombre, String valor, String ruta, Duration maxAge) {
		return ResponseCookie.from(nombre, valor)
				.httpOnly(true)
				.secure(secure)
				.sameSite(sameSite)
				.path(ruta)
				.maxAge(maxAge.isNegative() ? Duration.ZERO : maxAge)
				.build();
	}

	private static Optional<String> leer(HttpServletRequest request, String nombre) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return Optional.empty();
		}
		return Arrays.stream(cookies)
				.filter(c -> nombre.equals(c.getName()))
				.map(Cookie::getValue)
				.filter(valor -> valor != null && !valor.isBlank())
				.findFirst();
	}

}
