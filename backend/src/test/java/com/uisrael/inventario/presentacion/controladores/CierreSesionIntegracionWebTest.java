package com.uisrael.inventario.presentacion.controladores;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;
import com.uisrael.inventario.aplicacion.casosuso.impl.AuthUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.SesionesEnMemoria;
import com.uisrael.inventario.dominio.correo.IEmailSender;
import com.uisrael.inventario.dominio.entidades.Empleado;
import com.uisrael.inventario.dominio.entidades.UsuarioTi;
import com.uisrael.inventario.dominio.repositorios.IEmpleadoRepositorio;
import com.uisrael.inventario.dominio.repositorios.IUsuarioTiRepositorio;
import com.uisrael.inventario.dominio.valores.PoliticaSesion;
import com.uisrael.inventario.infraestructura.seguridad.ConfiguracionSeguridad;
import com.uisrael.inventario.presentacion.mapeadores.IAuthDtoMapperImpl;

import jakarta.servlet.http.Cookie;

/**
 * Recorre login -> peticion autenticada -> logout -> reutilizar las mismas
 * cookies, con el caso de uso real (no un mock) detras de la cadena de
 * Spring Security. Solo la persistencia es en memoria.
 */
@WebMvcTest(controllers = AuthController.class)
@Import({ ConfiguracionSeguridad.class, IAuthDtoMapperImpl.class, CierreSesionIntegracionWebTest.Contexto.class })
class CierreSesionIntegracionWebTest {

	private static final String LOGIN_JSON = "{\"correo\":\"ana@empresa.com\",\"contrasena\":\"correcta\"}";

	@TestConfiguration
	static class Contexto {

		@Bean
		Clock clock() {
			return Clock.systemDefaultZone();
		}

		@Bean
		SesionesEnMemoria sesionesEnMemoria() {
			return new SesionesEnMemoria();
		}

		@Bean
		IAuthUseCase authUseCase(SesionesEnMemoria sesiones, Clock clock) {
			UsuarioTi usuarioTi = new UsuarioTi();
			usuarioTi.setIdUsuarioTi(3);
			usuarioTi.setIdEmpleado(7);
			usuarioTi.setCorreo("ana@empresa.com");
			usuarioTi.setContrasena("hash");
			Empleado empleado = new Empleado();
			empleado.setIdEmpleado(7);
			empleado.setNombre("Ana");
			empleado.setApellido("Tecnica");
			empleado.setRol("administrador");
			empleado.setActivo(true);

			IUsuarioTiRepositorio usuarios = mock(IUsuarioTiRepositorio.class);
			when(usuarios.buscarPorCorreo("ana@empresa.com")).thenReturn(Optional.of(usuarioTi));
			when(usuarios.buscarPorId(3)).thenReturn(Optional.of(usuarioTi));
			IEmpleadoRepositorio empleados = mock(IEmpleadoRepositorio.class);
			when(empleados.buscarPorId(7)).thenReturn(Optional.of(empleado));
			PasswordEncoder encoder = mock(PasswordEncoder.class);
			when(encoder.matches(anyString(), anyString())).thenAnswer(inv -> "correcta".equals(inv.getArgument(0)));

			return new AuthUseCaseImpl(usuarios, empleados, sesiones, encoder, mock(IEmailSender.class),
					"http://localhost:5173",
					new PoliticaSesion(Duration.ofHours(2), Duration.ofMinutes(30), Duration.ofHours(8)), clock);
		}
	}

	@Autowired
	private MockMvc mvc;

	@Autowired
	private SesionesEnMemoria sesiones;

	@BeforeEach
	void limpiar() {
		sesiones.todas().clear();
	}

	@Test
	void despuesDelLogoutLasMismasCookiesYaNoAutentican() throws Exception {
		Cookie[] cookies = login();
		Cookie sesion = cookie(cookies, "INV_SESION");
		Cookie renovacion = cookie(cookies, "INV_RENOVACION");

		// Con sesion abierta, Spring autentica la peticion.
		mvc.perform(get("/api/auth/sesion").cookie(sesion))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.correo").value("ana@empresa.com"));

		MvcResult logout = mvc.perform(post("/api/auth/logout").cookie(sesion, renovacion))
				.andExpect(status().isNoContent())
				.andReturn();

		// El backend ordena al navegador borrar ambas cookies...
		assertEquals(0, logout.getResponse().getCookie("INV_SESION").getMaxAge());
		assertEquals(0, logout.getResponse().getCookie("INV_RENOVACION").getMaxAge());
		// ...y la sesion queda revocada en el servidor.
		assertTrue(sesiones.unica().isRevocada());

		// Aunque alguien conserve una copia de las cookies, ya no sirven.
		mvc.perform(get("/api/auth/sesion").cookie(sesion)).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/renovar").cookie(renovacion)).andExpect(status().isUnauthorized());
	}

	@Test
	void springNoGuardaLaAutenticacionEntrePeticiones() throws Exception {
		Cookie sesion = cookie(login(), "INV_SESION");

		MvcResult autenticada = mvc.perform(get("/api/auth/sesion").cookie(sesion))
				.andExpect(status().isOk())
				.andReturn();

		// Sin HttpSession: nada de JSESSIONID que pueda seguir vivo tras el logout.
		assertNull(autenticada.getRequest().getSession(false));
		assertNull(autenticada.getResponse().getCookie("JSESSIONID"));
		// El SecurityContext se limpia al terminar cada peticion.
		assertNull(SecurityContextHolder.getContext().getAuthentication());

		// Sin cookie, la siguiente peticion es anonima aunque la anterior estuviera autenticada.
		mvc.perform(get("/api/auth/sesion")).andExpect(status().isUnauthorized());
	}

	@Test
	void logoutSoloCierraLaSesionDeEseNavegador() throws Exception {
		Cookie equipoA = cookie(login(), "INV_SESION");
		Cookie equipoB = cookie(login(), "INV_SESION");

		mvc.perform(post("/api/auth/logout").cookie(equipoA)).andExpect(status().isNoContent());

		mvc.perform(get("/api/auth/sesion").cookie(equipoA)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/sesion").cookie(equipoB)).andExpect(status().isOk());
	}

	private Cookie[] login() throws Exception {
		MvcResult resultado = mvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON).content(LOGIN_JSON))
				.andExpect(status().isOk())
				.andReturn();
		return resultado.getResponse().getCookies();
	}

	private static Cookie cookie(Cookie[] cookies, String nombre) {
		Cookie encontrada = Arrays.stream(cookies).filter(c -> nombre.equals(c.getName())).findFirst().orElse(null);
		assertNotNull(encontrada, "falta la cookie " + nombre);
		return new Cookie(nombre, encontrada.getValue());
	}

}
