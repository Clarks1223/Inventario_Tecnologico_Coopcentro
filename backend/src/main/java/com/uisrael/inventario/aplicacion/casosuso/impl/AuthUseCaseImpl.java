package com.uisrael.inventario.aplicacion.casosuso.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;
import com.uisrael.inventario.dominio.correo.IEmailSender;
import com.uisrael.inventario.dominio.entidades.Empleado;
import com.uisrael.inventario.dominio.entidades.SesionActiva;
import com.uisrael.inventario.dominio.entidades.SesionIniciada;
import com.uisrael.inventario.dominio.entidades.SesionToken;
import com.uisrael.inventario.dominio.entidades.SesionUsuario;
import com.uisrael.inventario.dominio.entidades.UsuarioTi;
import com.uisrael.inventario.dominio.excepciones.NegocioException;
import com.uisrael.inventario.dominio.excepciones.SesionInvalidaException;
import com.uisrael.inventario.dominio.excepciones.SesionYaRenovadaException;
import com.uisrael.inventario.dominio.repositorios.IEmpleadoRepositorio;
import com.uisrael.inventario.dominio.repositorios.ISesionTokenRepositorio;
import com.uisrael.inventario.dominio.repositorios.IUsuarioTiRepositorio;
import com.uisrael.inventario.dominio.valores.PoliticaSesion;

public class AuthUseCaseImpl implements IAuthUseCase {

	private static final Logger log = LoggerFactory.getLogger(AuthUseCaseImpl.class);
	private static final int EXPIRACION_MINUTOS = 30;
	private static final int BYTES_TOKEN = 32;
	private static final int MAX_USER_AGENT = 255;
	/**
	 * Si dos pestanas renuevan a la vez, la segunda llega con el token que la
	 * primera acaba de rotar. Dentro de este margen no se trata como robo.
	 */
	private static final Duration MARGEN_RENOVACION_CONCURRENTE = Duration.ofSeconds(60);
	/** Las sesiones se borran un tiempo despues de vencer, no en el mismo instante. */
	private static final Duration RETENCION_SESIONES_VENCIDAS = Duration.ofDays(1);
	private static final String SESION_EXPIRADA = "La sesion ha expirado, vuelva a iniciar sesion";

	private static final SecureRandom RANDOM = new SecureRandom();

	private final IUsuarioTiRepositorio usuarioTiRepositorio;
	private final IEmpleadoRepositorio empleadoRepositorio;
	private final ISesionTokenRepositorio sesionRepositorio;
	private final PasswordEncoder passwordEncoder;
	private final IEmailSender emailSender;
	private final String frontendBaseUrl;
	private final PoliticaSesion politica;
	private final Clock clock;

	public AuthUseCaseImpl(IUsuarioTiRepositorio usuarioTiRepositorio, IEmpleadoRepositorio empleadoRepositorio,
			ISesionTokenRepositorio sesionRepositorio, PasswordEncoder passwordEncoder, IEmailSender emailSender,
			String frontendBaseUrl, PoliticaSesion politica, Clock clock) {
		this.usuarioTiRepositorio = usuarioTiRepositorio;
		this.empleadoRepositorio = empleadoRepositorio;
		this.sesionRepositorio = sesionRepositorio;
		this.passwordEncoder = passwordEncoder;
		this.emailSender = emailSender;
		// Sin "/" final: evita enlaces tipo http://host//restablecer-contrasena.
		this.frontendBaseUrl = frontendBaseUrl.trim().replaceAll("/+$", "");
		this.politica = politica;
		this.clock = clock;
	}

	@Override
	@Transactional
	public SesionIniciada iniciarSesion(String correo, String contrasena, String ip, String userAgent) {
		UsuarioTi usuarioTi = usuarioTiRepositorio.buscarPorCorreo(correo)
				.orElseThrow(() -> new NegocioException("Usuario o contraseña incorrectos"));

		if (!passwordEncoder.matches(contrasena, usuarioTi.getContrasena())) {
			throw new NegocioException("Usuario o contraseña incorrectos");
		}

		Empleado empleado = empleadoRepositorio.buscarPorId(usuarioTi.getIdEmpleado())
				.orElseThrow(() -> new NegocioException("Empleado no encontrado"));

		if (!empleado.isActivo()) {
			throw new NegocioException("Empleado sin acceso a la plataforma");
		}

		LocalDateTime ahora = ahora();
		SesionToken sesion = new SesionToken();
		sesion.setIdUsuarioTi(usuarioTi.getIdUsuarioTi());
		sesion.setFechaCreacion(ahora);
		sesion.setExpiraMaxima(ahora.plus(politica.duracionMaxima()));
		sesion.setIp(ip);
		sesion.setUserAgent(recortar(userAgent, MAX_USER_AGENT));
		return emitirTokens(sesion, aSesionUsuario(usuarioTi, empleado), ahora);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<SesionActiva> validarSesion(String tokenSesion) {
		if (tokenSesion == null || tokenSesion.isBlank()) {
			return Optional.empty();
		}
		LocalDateTime ahora = ahora();
		return sesionRepositorio.buscarPorHashSesion(hash(tokenSesion))
				.filter(sesion -> sesion.sesionVigente(ahora))
				.flatMap(sesion -> usuarioConAcceso(sesion.getIdUsuarioTi())
						.map(usuario -> new SesionActiva(sesion.getIdSesion(), usuario)));
	}

	@Override
	@Transactional(noRollbackFor = SesionInvalidaException.class)
	public SesionIniciada renovarSesion(String tokenRenovacion) {
		if (tokenRenovacion == null || tokenRenovacion.isBlank()) {
			throw new SesionInvalidaException(SESION_EXPIRADA);
		}
		String hashRenovacion = hash(tokenRenovacion);
		LocalDateTime ahora = ahora();

		Optional<SesionToken> encontrada = sesionRepositorio.buscarPorHashRenovacion(hashRenovacion);
		if (encontrada.isEmpty()) {
			detectarReutilizacion(hashRenovacion, ahora);
			throw new SesionInvalidaException(SESION_EXPIRADA);
		}

		SesionToken sesion = encontrada.get();
		if (!sesion.renovacionVigente(ahora)) {
			throw new SesionInvalidaException(SESION_EXPIRADA);
		}
		SesionUsuario usuario = usuarioConAcceso(sesion.getIdUsuarioTi()).orElse(null);
		if (usuario == null) {
			sesion.setRevocada(true);
			sesionRepositorio.guardar(sesion);
			throw new SesionInvalidaException(SESION_EXPIRADA);
		}

		sesion.setHashRenovacionAnterior(hashRenovacion);
		sesion.setFechaUltimaRenovacion(ahora);
		return emitirTokens(sesion, usuario, ahora);
	}

	@Override
	@Transactional
	public void cerrarSesion(String tokenSesion, String tokenRenovacion) {
		Optional<SesionToken> sesion = Optional.empty();
		if (tokenSesion != null && !tokenSesion.isBlank()) {
			sesion = sesionRepositorio.buscarPorHashSesion(hash(tokenSesion));
		}
		if (sesion.isEmpty() && tokenRenovacion != null && !tokenRenovacion.isBlank()) {
			sesion = sesionRepositorio.buscarPorHashRenovacion(hash(tokenRenovacion));
		}
		sesion.ifPresent(s -> {
			s.setRevocada(true);
			sesionRepositorio.guardar(s);
		});
	}

	@Override
	@Transactional
	public void cerrarOtrasSesiones(int idUsuarioTi, long idSesionActual) {
		sesionRepositorio.revocarOtrasDeUsuario(idUsuarioTi, idSesionActual);
	}

	@Override
	@Transactional
	public int eliminarSesionesVencidas() {
		return sesionRepositorio.eliminarVencidasAntesDe(ahora().minus(RETENCION_SESIONES_VENCIDAS));
	}

	@Override
	@Transactional
	public void solicitarRecuperacion(String correo) {
		UsuarioTi usuarioTi = usuarioTiRepositorio.buscarPorCorreo(correo).orElse(null);
		if (usuarioTi == null) {
			return;
		}

		Empleado empleado = empleadoRepositorio.buscarPorId(usuarioTi.getIdEmpleado())
				.orElseThrow(() -> new NegocioException("Empleado no encontrado"));

		String token = HexFormat.of().formatHex(bytesAleatorios());
		usuarioTi.setTokenRecuperacion(token);
		usuarioTi.setTokenRecuperacionExpiracion(ahora().plusMinutes(EXPIRACION_MINUTOS));
		usuarioTiRepositorio.guardar(usuarioTi);

		String enlace = frontendBaseUrl + "/restablecer-contrasena?token=" + token;
		try {
			emailSender.enviarCorreoRecuperacion(usuarioTi.getCorreo(), empleado.getNombre(), enlace);
		} catch (Exception e) {
			log.error("Error enviando el correo de recuperacion de contrasena", e);
		}
	}

	@Override
	@Transactional
	public void restablecerContrasena(String token, String contrasenaNueva, String confirmarContrasenaNueva) {
		if (!contrasenaNueva.equals(confirmarContrasenaNueva)) {
			throw new NegocioException("La confirmacion no coincide con la nueva contrasena");
		}
		if (contrasenaNueva.length() < 8) {
			throw new NegocioException("La nueva contrasena debe tener al menos 8 caracteres");
		}

		UsuarioTi usuarioTi = usuarioTiRepositorio.buscarPorTokenRecuperacion(token)
				.orElseThrow(() -> new NegocioException("El enlace de recuperacion no es valido"));

		if (usuarioTi.getTokenRecuperacionExpiracion() == null
				|| usuarioTi.getTokenRecuperacionExpiracion().isBefore(ahora())) {
			throw new NegocioException("El enlace de recuperacion ha expirado");
		}

		usuarioTi.setContrasena(passwordEncoder.encode(contrasenaNueva));
		usuarioTi.setDebeCambiarContrasena(false);
		usuarioTi.setTokenRecuperacion(null);
		usuarioTi.setTokenRecuperacionExpiracion(null);
		usuarioTi.setFechaActualizacion(ahora());
		usuarioTiRepositorio.guardar(usuarioTi);
		// Quien pidio la recuperacion puede no ser quien tenia la sesion abierta.
		sesionRepositorio.revocarTodasDeUsuario(usuarioTi.getIdUsuarioTi());
	}

	/**
	 * Genera tokens nuevos para la sesion (al iniciarla o al renovarla) sin
	 * pasarse nunca del tope absoluto. Los anteriores dejan de servir.
	 */
	private SesionIniciada emitirTokens(SesionToken sesion, SesionUsuario usuario, LocalDateTime ahora) {
		String tokenSesion = nuevoToken();
		String tokenRenovacion = nuevoToken();
		LocalDateTime expiraSesion = minimo(ahora.plus(politica.duracionSesion()), sesion.getExpiraMaxima());
		LocalDateTime expiraRenovacion = minimo(expiraSesion.plus(politica.ventanaRenovacion()),
				sesion.getExpiraMaxima());

		sesion.setHashSesion(hash(tokenSesion));
		sesion.setHashRenovacion(hash(tokenRenovacion));
		sesion.setExpiraSesion(expiraSesion);
		sesion.setExpiraRenovacion(expiraRenovacion);
		sesionRepositorio.guardar(sesion);
		return new SesionIniciada(usuario, tokenSesion, tokenRenovacion, expiraSesion, expiraRenovacion);
	}

	/**
	 * Un token de renovacion ya rotado solo deberia volver a aparecer si alguien
	 * lo copio. Pasado el margen de pestanas concurrentes se cierran todas las
	 * sesiones del usuario.
	 */
	private void detectarReutilizacion(String hashRenovacion, LocalDateTime ahora) {
		Optional<SesionToken> rotada = sesionRepositorio.buscarPorHashRenovacionAnterior(hashRenovacion);
		if (rotada.isEmpty() || rotada.get().isRevocada()) {
			return;
		}
		SesionToken sesion = rotada.get();
		LocalDateTime rotadaEn = sesion.getFechaUltimaRenovacion();
		if (rotadaEn != null && ahora.isBefore(rotadaEn.plus(MARGEN_RENOVACION_CONCURRENTE))) {
			throw new SesionYaRenovadaException("La sesion ya fue renovada");
		}
		log.warn("Reutilizacion de un token de renovacion del usuario TI {}: se cierran todas sus sesiones",
				sesion.getIdUsuarioTi());
		sesionRepositorio.revocarTodasDeUsuario(sesion.getIdUsuarioTi());
	}

	/** Usuario de la sesion, solo si sigue existiendo y su empleado sigue activo. */
	private Optional<SesionUsuario> usuarioConAcceso(int idUsuarioTi) {
		return usuarioTiRepositorio.buscarPorId(idUsuarioTi)
				.flatMap(usuarioTi -> empleadoRepositorio.buscarPorId(usuarioTi.getIdEmpleado())
						.filter(Empleado::isActivo)
						.map(empleado -> aSesionUsuario(usuarioTi, empleado)));
	}

	private static SesionUsuario aSesionUsuario(UsuarioTi usuarioTi, Empleado empleado) {
		return new SesionUsuario(usuarioTi.getIdUsuarioTi(), empleado.getIdEmpleado(), empleado.getNombre(),
				empleado.getApellido(), usuarioTi.getCorreo(), empleado.getRol(), usuarioTi.isDebeCambiarContrasena());
	}

	private LocalDateTime ahora() {
		return LocalDateTime.now(clock);
	}

	private static LocalDateTime minimo(LocalDateTime a, LocalDateTime b) {
		return a.isBefore(b) ? a : b;
	}

	private static String recortar(String texto, int maximo) {
		return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
	}

	private static byte[] bytesAleatorios() {
		byte[] bytes = new byte[BYTES_TOKEN];
		RANDOM.nextBytes(bytes);
		return bytes;
	}

	private static String nuevoToken() {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytesAleatorios());
	}

	/**
	 * SHA-256 basta: el token ya es aleatorio de 256 bits, y a diferencia de
	 * BCrypt permite buscar la sesion por su hash.
	 */
	static String hash(String token) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 no disponible", e);
		}
	}

}
