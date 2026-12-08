package com.uisrael.inventario.aplicacion.casosuso.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.uisrael.inventario.dominio.correo.IEmailSender;
import com.uisrael.inventario.dominio.entidades.Empleado;
import com.uisrael.inventario.dominio.entidades.SesionIniciada;
import com.uisrael.inventario.dominio.entidades.SesionToken;
import com.uisrael.inventario.dominio.entidades.UsuarioTi;
import com.uisrael.inventario.dominio.excepciones.NegocioException;
import com.uisrael.inventario.dominio.excepciones.SesionInvalidaException;
import com.uisrael.inventario.dominio.excepciones.SesionYaRenovadaException;
import com.uisrael.inventario.dominio.repositorios.IEmpleadoRepositorio;
import com.uisrael.inventario.dominio.repositorios.IUsuarioTiRepositorio;
import com.uisrael.inventario.dominio.valores.PoliticaSesion;

class AuthUseCaseImplSesionTest {

	private static final int ID_USUARIO_TI = 3;
	private static final int ID_EMPLEADO = 7;
	private static final LocalDateTime INICIO = LocalDateTime.of(2026, 12, 8, 8, 0);

	private RelojAjustable reloj;
	private SesionesEnMemoria sesiones;
	private Empleado empleado;
	private AuthUseCaseImpl authUseCase;

	@BeforeEach
	void setUp() {
		reloj = new RelojAjustable(INICIO);
		sesiones = new SesionesEnMemoria();

		UsuarioTi usuarioTi = new UsuarioTi();
		usuarioTi.setIdUsuarioTi(ID_USUARIO_TI);
		usuarioTi.setIdEmpleado(ID_EMPLEADO);
		usuarioTi.setCorreo("ana@empresa.com");
		usuarioTi.setContrasena("hash");

		empleado = new Empleado();
		empleado.setIdEmpleado(ID_EMPLEADO);
		empleado.setNombre("Ana");
		empleado.setApellido("Tecnica");
		empleado.setRol("administrador");
		empleado.setActivo(true);

		IUsuarioTiRepositorio usuarioTiRepositorio = mock(IUsuarioTiRepositorio.class);
		when(usuarioTiRepositorio.buscarPorCorreo("ana@empresa.com")).thenReturn(Optional.of(usuarioTi));
		when(usuarioTiRepositorio.buscarPorId(ID_USUARIO_TI)).thenReturn(Optional.of(usuarioTi));
		IEmpleadoRepositorio empleadoRepositorio = mock(IEmpleadoRepositorio.class);
		when(empleadoRepositorio.buscarPorId(ID_EMPLEADO)).thenAnswer(inv -> Optional.of(empleado));
		PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
		when(passwordEncoder.matches(anyString(), anyString()))
				.thenAnswer(inv -> "correcta".equals(inv.getArgument(0)));

		PoliticaSesion politica = new PoliticaSesion(Duration.ofHours(2), Duration.ofMinutes(30), Duration.ofHours(8));
		authUseCase = new AuthUseCaseImpl(usuarioTiRepositorio, empleadoRepositorio, sesiones, passwordEncoder,
				mock(IEmailSender.class), "http://localhost:5173", politica, reloj);
	}

	@Test
	void loginEmiteTokensConLosTiemposConfiguradosYGuardaSoloElHash() {
		SesionIniciada sesion = login();

		assertEquals(INICIO.plusHours(2), sesion.expiraSesion());
		assertEquals(INICIO.plusHours(2).plusMinutes(30), sesion.expiraRenovacion());
		SesionToken guardada = sesiones.unica();
		assertNotEquals(sesion.tokenSesion(), guardada.getHashSesion());
		assertEquals(AuthUseCaseImpl.hash(sesion.tokenSesion()), guardada.getHashSesion());
		assertEquals(INICIO.plusHours(8), guardada.getExpiraMaxima());
	}

	@Test
	void loginConContrasenaIncorrectaNoCreaSesion() {
		assertThrows(NegocioException.class,
				() -> authUseCase.iniciarSesion("ana@empresa.com", "otra", "127.0.0.1", "test"));
		assertTrue(sesiones.todas.isEmpty());
	}

	@Test
	void laSesionEsValidaHastaQueVence() {
		SesionIniciada sesion = login();

		reloj.avanzar(Duration.ofMinutes(119));
		assertEquals(ID_USUARIO_TI,
				authUseCase.validarSesion(sesion.tokenSesion()).orElseThrow().usuario().getIdUsuarioTi());

		reloj.avanzar(Duration.ofMinutes(1));
		assertTrue(authUseCase.validarSesion(sesion.tokenSesion()).isEmpty());
	}

	@Test
	void tokenDesconocidoOVacioNoEsValido() {
		login();
		assertTrue(authUseCase.validarSesion("inventado").isEmpty());
		assertTrue(authUseCase.validarSesion(null).isEmpty());
	}

	@Test
	void empleadoDesactivadoPierdeLaSesionDeInmediato() {
		SesionIniciada sesion = login();
		empleado.setActivo(false);
		assertTrue(authUseCase.validarSesion(sesion.tokenSesion()).isEmpty());
	}

	@Test
	void seRenuevaDentroDeLosTreintaMinutosPosterioresYRotaLosTokens() {
		SesionIniciada original = login();
		reloj.avanzar(Duration.ofMinutes(140));

		SesionIniciada renovada = authUseCase.renovarSesion(original.tokenRenovacion());

		assertNotEquals(original.tokenSesion(), renovada.tokenSesion());
		assertNotEquals(original.tokenRenovacion(), renovada.tokenRenovacion());
		assertEquals(reloj.ahora().plusHours(2), renovada.expiraSesion());
		assertTrue(authUseCase.validarSesion(renovada.tokenSesion()).isPresent());
		assertTrue(authUseCase.validarSesion(original.tokenSesion()).isEmpty());
	}

	@Test
	void pasadaLaVentanaDeRenovacionHayQueVolverAIniciarSesion() {
		SesionIniciada sesion = login();
		reloj.avanzar(Duration.ofMinutes(150));

		assertThrows(SesionInvalidaException.class, () -> authUseCase.renovarSesion(sesion.tokenRenovacion()));
	}

	@Test
	void laRenovacionNoPasaDelTopeAbsoluto() {
		SesionIniciada sesion = login();
		for (int i = 0; i < 3; i++) {
			reloj.avanzar(Duration.ofHours(2));
			sesion = authUseCase.renovarSesion(sesion.tokenRenovacion());
		}
		// Van 6 h: la sesion nueva se recorta a las 8 h del login, sin ventana extra.
		assertEquals(INICIO.plusHours(8), sesion.expiraSesion());
		assertEquals(INICIO.plusHours(8), sesion.expiraRenovacion());

		reloj.avanzar(Duration.ofHours(2));
		String tokenRenovacion = sesion.tokenRenovacion();
		assertThrows(SesionInvalidaException.class, () -> authUseCase.renovarSesion(tokenRenovacion));
	}

	@Test
	void renovacionConcurrenteDeOtraPestanaNoCierraLaSesion() {
		SesionIniciada original = login();
		reloj.avanzar(Duration.ofMinutes(125));
		SesionIniciada renovada = authUseCase.renovarSesion(original.tokenRenovacion());

		reloj.avanzar(Duration.ofSeconds(5));
		assertThrows(SesionYaRenovadaException.class, () -> authUseCase.renovarSesion(original.tokenRenovacion()));
		assertTrue(authUseCase.validarSesion(renovada.tokenSesion()).isPresent());
	}

	@Test
	void reutilizarUnTokenDeRenovacionViejoCierraTodasLasSesiones() {
		SesionIniciada original = login();
		reloj.avanzar(Duration.ofMinutes(125));
		SesionIniciada renovada = authUseCase.renovarSesion(original.tokenRenovacion());

		reloj.avanzar(Duration.ofMinutes(5));
		assertThrows(SesionInvalidaException.class, () -> authUseCase.renovarSesion(original.tokenRenovacion()));
		assertTrue(authUseCase.validarSesion(renovada.tokenSesion()).isEmpty());
	}

	@Test
	void cerrarSesionInvalidaAmbosTokens() {
		SesionIniciada sesion = login();

		authUseCase.cerrarSesion(sesion.tokenSesion(), sesion.tokenRenovacion());

		assertTrue(authUseCase.validarSesion(sesion.tokenSesion()).isEmpty());
		assertThrows(SesionInvalidaException.class, () -> authUseCase.renovarSesion(sesion.tokenRenovacion()));
	}

	@Test
	void cerrarOtrasSesionesConservaLaActual() {
		SesionIniciada actual = login();
		SesionIniciada otroEquipo = login();
		long idActual = authUseCase.validarSesion(actual.tokenSesion()).orElseThrow().idSesion();

		authUseCase.cerrarOtrasSesiones(ID_USUARIO_TI, idActual);

		assertTrue(authUseCase.validarSesion(actual.tokenSesion()).isPresent());
		assertTrue(authUseCase.validarSesion(otroEquipo.tokenSesion()).isEmpty());
	}

	@Test
	void eliminaSoloLasSesionesVencidasHaceMasDeUnDia() {
		login();
		reloj.avanzar(Duration.ofHours(26));
		SesionIniciada reciente = login();

		assertEquals(0, authUseCase.eliminarSesionesVencidas());
		reloj.avanzar(Duration.ofHours(1));
		assertEquals(1, authUseCase.eliminarSesionesVencidas());
		assertEquals(1, sesiones.todas.size());
		assertTrue(authUseCase.validarSesion(reciente.tokenSesion()).isPresent());
	}

	@Test
	void politicaRechazaTiemposIncoherentes() {
		assertThrows(IllegalArgumentException.class,
				() -> new PoliticaSesion(Duration.ZERO, Duration.ofMinutes(30), Duration.ofHours(8)));
		assertThrows(IllegalArgumentException.class,
				() -> new PoliticaSesion(Duration.ofHours(2), Duration.ofMinutes(30), Duration.ofHours(1)));
	}

	private SesionIniciada login() {
		return authUseCase.iniciarSesion("ana@empresa.com", "correcta", "127.0.0.1", "test");
	}

	/** Reloj de prueba que se puede adelantar. */
	private static final class RelojAjustable extends Clock {
		private Instant instante;

		RelojAjustable(LocalDateTime inicio) {
			this.instante = inicio.toInstant(ZoneOffset.UTC);
		}

		void avanzar(Duration duracion) {
			instante = instante.plus(duracion);
		}

		LocalDateTime ahora() {
			return LocalDateTime.ofInstant(instante, ZoneOffset.UTC);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return instante;
		}
	}

}
