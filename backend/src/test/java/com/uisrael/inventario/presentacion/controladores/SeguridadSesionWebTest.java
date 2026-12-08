package com.uisrael.inventario.presentacion.controladores;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IUsuarioTiUseCase;
import com.uisrael.inventario.dominio.entidades.SesionActiva;
import com.uisrael.inventario.dominio.entidades.SesionIniciada;
import com.uisrael.inventario.dominio.entidades.SesionUsuario;
import com.uisrael.inventario.infraestructura.seguridad.ConfiguracionSeguridad;
import com.uisrael.inventario.presentacion.mapeadores.IAuthDtoMapperImpl;
import com.uisrael.inventario.presentacion.mapeadores.IUsuarioTiDtoMapper;

import jakarta.servlet.http.Cookie;

/** Verifica la cadena de seguridad real (cookies, 401, CSRF) sin base de datos. */
@WebMvcTest(controllers = { AuthController.class, UsuarioTiController.class })
@Import({ ConfiguracionSeguridad.class, IAuthDtoMapperImpl.class, SeguridadSesionWebTest.Reloj.class })
class SeguridadSesionWebTest {

	private static final SesionUsuario USUARIO = new SesionUsuario(3, 7, "Ana", "Tecnica", "ana@empresa.com",
			"administrador", false);
	private static final String LOGIN_JSON = "{\"correo\":\"ana@empresa.com\",\"contrasena\":\"correcta\"}";
	private static final String CAMBIO_JSON = "{\"contrasenaActual\":\"actual123\",\"contrasenaNueva\":\"nueva12345\","
			+ "\"confirmarContrasenaNueva\":\"nueva12345\"}";

	@TestConfiguration
	static class Reloj {
		@Bean
		Clock clock() {
			return Clock.systemDefaultZone();
		}
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private IAuthUseCase authUseCase;

	@MockitoBean
	private IUsuarioTiUseCase usuarioTiUseCase;

	@MockitoBean
	private IUsuarioTiDtoMapper usuarioTiDtoMapper;

	@Test
	void sinCookieLaApiRespondeNoAutorizado() throws Exception {
		mvc.perform(get("/api/auth/sesion"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value(containsString("sesion")));
		mvc.perform(get("/api/usuarios-ti")).andExpect(status().isUnauthorized());
	}

	@Test
	void loginEscribeCookiesHttpOnlyYNoDevuelveLosTokens() throws Exception {
		LocalDateTime ahora = LocalDateTime.now();
		when(authUseCase.iniciarSesion(eq("ana@empresa.com"), eq("correcta"), anyString(), any()))
				.thenReturn(new SesionIniciada(USUARIO, "token-sesion", "token-renovacion", ahora.plusHours(2),
						ahora.plusHours(2).plusMinutes(30)));

		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_JSON))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.idUsuarioTi").value(3))
				.andExpect(jsonPath("$.tokenSesion").doesNotExist())
				.andExpect(header().stringValues("Set-Cookie", hasItems(
						containsString("INV_SESION=token-sesion"),
						containsString("INV_RENOVACION=token-renovacion"))))
				.andExpect(header().stringValues("Set-Cookie", hasItem(allOf("INV_SESION=", "Path=/api;", "HttpOnly",
						"SameSite=Strict"))))
				.andExpect(header().stringValues("Set-Cookie", hasItem(allOf("INV_RENOVACION=", "Path=/api/auth",
						"HttpOnly"))));
	}

	@Test
	void conCookieValidaSeObtieneLaSesion() throws Exception {
		when(authUseCase.validarSesion("token-sesion")).thenReturn(Optional.of(new SesionActiva(10L, USUARIO)));

		mvc.perform(get("/api/auth/sesion").cookie(new Cookie("INV_SESION", "token-sesion")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.correo").value("ana@empresa.com"));
	}

	@Test
	void peticionQueModificaSinTokenCsrfEsRechazada() throws Exception {
		when(authUseCase.validarSesion("token-sesion")).thenReturn(Optional.of(new SesionActiva(10L, USUARIO)));

		mvc.perform(patch("/api/usuarios-ti/3/contrasena").cookie(new Cookie("INV_SESION", "token-sesion"))
				.contentType(MediaType.APPLICATION_JSON).content(CAMBIO_JSON))
				.andExpect(status().isForbidden());
		verify(usuarioTiUseCase, never()).cambiarContrasena(anyInt(), any(), any(), any());
	}

	@Test
	void cambiarContrasenaConCsrfCierraLasOtrasSesiones() throws Exception {
		when(authUseCase.validarSesion("token-sesion")).thenReturn(Optional.of(new SesionActiva(10L, USUARIO)));
		Cookie xsrf = obtenerCookieCsrf();

		mvc.perform(patch("/api/usuarios-ti/3/contrasena")
				.cookie(new Cookie("INV_SESION", "token-sesion"), xsrf)
				.header("X-XSRF-TOKEN", xsrf.getValue())
				.contentType(MediaType.APPLICATION_JSON).content(CAMBIO_JSON))
				.andExpect(status().isNoContent());
		verify(usuarioTiUseCase).cambiarContrasena(3, "actual123", "nueva12345", "nueva12345");
		verify(authUseCase).cerrarOtrasSesiones(3, 10L);
	}

	@Test
	void noSePuedeCambiarLaContrasenaDeOtroUsuario() throws Exception {
		when(authUseCase.validarSesion("token-sesion")).thenReturn(Optional.of(new SesionActiva(10L, USUARIO)));
		Cookie xsrf = obtenerCookieCsrf();

		mvc.perform(patch("/api/usuarios-ti/99/contrasena")
				.cookie(new Cookie("INV_SESION", "token-sesion"), xsrf)
				.header("X-XSRF-TOKEN", xsrf.getValue())
				.contentType(MediaType.APPLICATION_JSON).content(CAMBIO_JSON))
				.andExpect(status().isForbidden());
		verify(usuarioTiUseCase, never()).cambiarContrasena(anyInt(), any(), any(), any());
	}

	@Test
	void renovarConTokenInvalidoBorraLasCookies() throws Exception {
		when(authUseCase.renovarSesion("vieja"))
				.thenThrow(new com.uisrael.inventario.dominio.excepciones.SesionInvalidaException("expirada"));

		mvc.perform(post("/api/auth/renovar").cookie(new Cookie("INV_RENOVACION", "vieja")))
				.andExpect(status().isUnauthorized())
				.andExpect(header().stringValues("Set-Cookie", hasItem(allOf("INV_SESION=", "Max-Age=0"))));
	}

	@Test
	void logoutRevocaYBorraLasCookies() throws Exception {
		mvc.perform(post("/api/auth/logout").cookie(new Cookie("INV_SESION", "s"), new Cookie("INV_RENOVACION", "r")))
				.andExpect(status().isNoContent())
				.andExpect(header().stringValues("Set-Cookie", hasItem(allOf("INV_RENOVACION=", "Max-Age=0"))));
		verify(authUseCase).cerrarSesion("s", "r");
	}

	/** Cualquier respuesta trae la cookie XSRF-TOKEN, como la recibe el navegador. */
	private Cookie obtenerCookieCsrf() throws Exception {
		MvcResult resultado = mvc.perform(get("/api/auth/sesion").cookie(new Cookie("INV_SESION", "token-sesion")))
				.andReturn();
		Cookie xsrf = resultado.getResponse().getCookie("XSRF-TOKEN");
		org.junit.jupiter.api.Assertions.assertNotNull(xsrf, "la respuesta debe traer la cookie XSRF-TOKEN");
		return xsrf;
	}

	private static org.hamcrest.Matcher<String> allOf(String... partes) {
		return org.hamcrest.Matchers.allOf(java.util.Arrays.stream(partes).map(p -> containsString(p))
				.<org.hamcrest.Matcher<? super String>>map(m -> m).toList());
	}

}
