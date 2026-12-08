package com.uisrael.inventario.presentacion.controladores;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IUsuarioTiUseCase;
import com.uisrael.inventario.dominio.entidades.SesionActiva;
import com.uisrael.inventario.dominio.entidades.UsuarioTi;
import com.uisrael.inventario.presentacion.dto.request.CambiarContrasenaRequestDto;
import com.uisrael.inventario.presentacion.dto.request.UsuarioTiRequestDto;
import com.uisrael.inventario.presentacion.dto.response.UsuarioTiResponseDto;
import com.uisrael.inventario.presentacion.mapeadores.IUsuarioTiDtoMapper;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/usuarios-ti")
public class UsuarioTiController {

	private final IUsuarioTiUseCase usuarioTiUseCase;
	private final IUsuarioTiDtoMapper mapper;
	private final IAuthUseCase authUseCase;

	public UsuarioTiController(IUsuarioTiUseCase usuarioTiUseCase, IUsuarioTiDtoMapper mapper, IAuthUseCase authUseCase) {
		this.usuarioTiUseCase = usuarioTiUseCase;
		this.mapper = mapper;
		this.authUseCase = authUseCase;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public UsuarioTiResponseDto guardar(@Valid @RequestBody UsuarioTiRequestDto requestDto) {
		UsuarioTi usuarioTi = mapper.toDomain(requestDto);
		return mapper.toResponseDto(usuarioTiUseCase.guardar(usuarioTi));
	}

	@GetMapping
	public List<UsuarioTiResponseDto> listarTodos() {
		return usuarioTiUseCase.listarTodos().stream().map(mapper::toResponseDto).toList();
	}

	@GetMapping("/{id}")
	public UsuarioTiResponseDto buscarPorId(@PathVariable("id") int id) {
		return mapper.toResponseDto(usuarioTiUseCase.buscarPorId(id));
	}

	@PutMapping("/{id}")
	public UsuarioTiResponseDto actualizar(@PathVariable("id") int id, @Valid @RequestBody UsuarioTiRequestDto requestDto) {
		UsuarioTi usuarioTi = mapper.toDomain(requestDto);
		usuarioTi.setIdUsuarioTi(id);
		return mapper.toResponseDto(usuarioTiUseCase.guardar(usuarioTi));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> eliminar(@PathVariable("id") int id) {
		usuarioTiUseCase.eliminar(id);
		return ResponseEntity.noContent().build();
	}

	/**
	 * Cada usuario solo cambia su propia contrasena. Al cambiarla se cierran sus
	 * demas sesiones abiertas (otros equipos o navegadores) y se conserva esta.
	 */
	@PatchMapping("/{id}/contrasena")
	public ResponseEntity<Void> cambiarContrasena(@PathVariable("id") int id,
			@Valid @RequestBody CambiarContrasenaRequestDto requestDto, @AuthenticationPrincipal SesionActiva sesion) {
		if (id != sesion.usuario().getIdUsuarioTi()) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
		}
		usuarioTiUseCase.cambiarContrasena(id, requestDto.getContrasenaActual(), requestDto.getContrasenaNueva(),
				requestDto.getConfirmarContrasenaNueva());
		authUseCase.cerrarOtrasSesiones(id, sesion.idSesion());
		return ResponseEntity.noContent().build();
	}

}
