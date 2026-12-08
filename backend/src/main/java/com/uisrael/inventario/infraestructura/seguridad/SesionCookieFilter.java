package com.uisrael.inventario.infraestructura.seguridad;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;
import com.uisrael.inventario.dominio.entidades.SesionActiva;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Autentica cada peticion con la cookie de sesion. Si no hay cookie o la
 * sesion no es valida la peticion sigue como anonima, y Spring Security
 * responde 401 en las rutas protegidas. El principal es un {@link SesionActiva}.
 */
public class SesionCookieFilter extends OncePerRequestFilter {

	private final IAuthUseCase authUseCase;
	private final CookiesSesion cookies;

	public SesionCookieFilter(IAuthUseCase authUseCase, CookiesSesion cookies) {
		this.authUseCase = authUseCase;
		this.cookies = cookies;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		cookies.leerSesion(request)
				.flatMap(authUseCase::validarSesion)
				.ifPresent(SesionCookieFilter::autenticar);
		chain.doFilter(request, response);
	}

	private static void autenticar(SesionActiva sesion) {
		String rol = sesion.usuario().getRol();
		List<SimpleGrantedAuthority> permisos = rol == null || rol.isBlank() ? List.of()
				: List.of(new SimpleGrantedAuthority("ROLE_" + rol.trim().toUpperCase(Locale.ROOT)));
		SecurityContext contexto = SecurityContextHolder.createEmptyContext();
		contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(sesion, null, permisos));
		SecurityContextHolder.setContext(contexto);
	}

}
