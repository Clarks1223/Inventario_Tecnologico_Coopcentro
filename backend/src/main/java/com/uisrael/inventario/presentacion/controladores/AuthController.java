package com.uisrael.inventario.presentacion.controladores;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;
import com.uisrael.inventario.dominio.entidades.SesionActiva;
import com.uisrael.inventario.dominio.entidades.SesionIniciada;
import com.uisrael.inventario.dominio.excepciones.SesionInvalidaException;
import com.uisrael.inventario.infraestructura.seguridad.CookiesSesion;
import com.uisrael.inventario.presentacion.dto.request.LoginRequestDto;
import com.uisrael.inventario.presentacion.dto.request.RestablecerContrasenaRequestDto;
import com.uisrael.inventario.presentacion.dto.request.SolicitarRecuperacionRequestDto;
import com.uisrael.inventario.presentacion.dto.response.ErrorResponseDto;
import com.uisrael.inventario.presentacion.dto.response.LoginResponseDto;
import com.uisrael.inventario.presentacion.mapeadores.IAuthDtoMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Los tokens nunca van en el cuerpo de la respuesta: viajan solo en cookies
 * HttpOnly, asi que el JavaScript de la pagina no puede leerlos ni filtrarlos.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final IAuthUseCase authUseCase;
	private final IAuthDtoMapper mapper;
	private final CookiesSesion cookies;

	public AuthController(IAuthUseCase authUseCase, IAuthDtoMapper mapper, CookiesSesion cookies) {
		this.authUseCase = authUseCase;
		this.mapper = mapper;
		this.cookies = cookies;
	}

	@PostMapping("/login")
	public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto requestDto,
			HttpServletRequest request) {
		SesionIniciada sesion = authUseCase.iniciarSesion(requestDto.getCorreo(), requestDto.getContrasena(),
				request.getRemoteAddr(), request.getHeader("User-Agent"));
		return ResponseEntity.ok().headers(cookies.crear(sesion)).body(mapper.toResponseDto(sesion.usuario()));
	}

	/** Emite tokens nuevos a partir de la cookie de renovacion; la anterior deja de servir. */
	@PostMapping("/renovar")
	public ResponseEntity<?> renovar(HttpServletRequest request) {
		try {
			SesionIniciada sesion = authUseCase.renovarSesion(cookies.leerRenovacion(request).orElse(null));
			return ResponseEntity.ok().headers(cookies.crear(sesion)).body(mapper.toResponseDto(sesion.usuario()));
		} catch (SesionInvalidaException e) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).headers(cookies.borrar())
					.body(new ErrorResponseDto(e.getMessage()));
		}
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		authUseCase.cerrarSesion(cookies.leerSesion(request).orElse(null),
				cookies.leerRenovacion(request).orElse(null));
		return ResponseEntity.noContent().headers(cookies.borrar()).build();
	}

	/** Usuario de la sesion actual; el frontend lo pide al cargar la pagina. */
	@GetMapping("/sesion")
	public LoginResponseDto sesion(@AuthenticationPrincipal SesionActiva sesion) {
		return mapper.toResponseDto(sesion.usuario());
	}

	@PostMapping("/solicitar-recuperacion")
	public ResponseEntity<Void> solicitarRecuperacion(@Valid @RequestBody SolicitarRecuperacionRequestDto requestDto) {
		authUseCase.solicitarRecuperacion(requestDto.getCorreo());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/restablecer-contrasena")
	public ResponseEntity<Void> restablecerContrasena(@Valid @RequestBody RestablecerContrasenaRequestDto requestDto) {
		authUseCase.restablecerContrasena(requestDto.getToken(), requestDto.getContrasenaNueva(),
				requestDto.getConfirmarContrasenaNueva());
		return ResponseEntity.noContent().build();
	}

}
