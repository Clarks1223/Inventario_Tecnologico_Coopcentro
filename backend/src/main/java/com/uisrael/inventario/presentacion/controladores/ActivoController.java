package com.uisrael.inventario.presentacion.controladores;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IActivoDetalleUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IActivoUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IGrupoActivosUseCase;
import com.uisrael.inventario.dominio.entidades.Activo;
import com.uisrael.inventario.dominio.entidades.SesionActiva;
import com.uisrael.inventario.dominio.entidades.ActivoDetalle;
import com.uisrael.inventario.dominio.entidades.GrupoActivos;
import com.uisrael.inventario.presentacion.dto.request.ActivoRequestDto;
import com.uisrael.inventario.presentacion.dto.response.ActivoResponseDto;
import com.uisrael.inventario.presentacion.mapeadores.IActivoDetalleDtoMapper;
import com.uisrael.inventario.presentacion.mapeadores.IActivoDtoMapper;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/activos")
public class ActivoController {

	private final IActivoUseCase activoUseCase;
	private final IActivoDetalleUseCase activoDetalleUseCase;
	private final IActivoDtoMapper mapper;
	private final IActivoDetalleDtoMapper detalleMapper;
	private final IGrupoActivosUseCase grupoActivosUseCase;

	public ActivoController(IActivoUseCase activoUseCase, IActivoDetalleUseCase activoDetalleUseCase,
			IActivoDtoMapper mapper, IActivoDetalleDtoMapper detalleMapper, IGrupoActivosUseCase grupoActivosUseCase) {
		this.activoUseCase = activoUseCase;
		this.activoDetalleUseCase = activoDetalleUseCase;
		this.mapper = mapper;
		this.detalleMapper = detalleMapper;
		this.grupoActivosUseCase = grupoActivosUseCase;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ActivoResponseDto guardar(@Valid @RequestBody ActivoRequestDto requestDto,
			@AuthenticationPrincipal SesionActiva sesion) {
		Activo activo = mapper.toDomain(requestDto);
		activo.setCreatedAt(LocalDateTime.now());
		activo.setUpdatedAt(LocalDateTime.now());
		ActivoDetalle detalle = requestDto.getDetalle() == null ? null : detalleMapper.toDomain(requestDto.getDetalle());
		Activo guardado = activoUseCase.guardar(activo, detalle, sesion.usuario().getIdUsuarioTi());
		return enriquecerConDetalle(mapper.toResponseDto(guardado));
	}

	@GetMapping
	public List<ActivoResponseDto> listarTodos() {
		Map<Integer, ActivoDetalle> detallesPorActivo = activoDetalleUseCase.listarTodos().stream()
				.collect(Collectors.toMap(ActivoDetalle::getIdActivo, Function.identity()));
		Map<Integer, String> nombresDeGrupo = nombresDeGrupo();

		return activoUseCase.listarTodos().stream()
				.map(mapper::toResponseDto)
				.map(responseDto -> {
					ActivoDetalle detalle = detallesPorActivo.get(responseDto.getIdActivo());
					if (detalle != null) {
						responseDto.setDetalle(detalleMapper.toResponseDto(detalle));
					}
					return conNombreDeGrupo(responseDto, nombresDeGrupo);
				})
				.toList();
	}

	@GetMapping("/{id}")
	public ActivoResponseDto buscarPorId(@PathVariable("id") int id) {
		return conNombreDeGrupo(enriquecerConDetalle(mapper.toResponseDto(activoUseCase.buscarPorId(id))),
				nombresDeGrupo());
	}

	@PutMapping("/{id}")
	public ActivoResponseDto actualizar(@PathVariable("id") int id, @Valid @RequestBody ActivoRequestDto requestDto,
			@AuthenticationPrincipal SesionActiva sesion) {
		Activo existente = activoUseCase.buscarPorId(id);
		Activo activo = mapper.toDomain(requestDto);
		activo.setIdActivo(id);
		// La pertenencia a un grupo solo se cambia desde /api/grupos: editar el
		// activo no debe sacarlo de su grupo.
		activo.setIdGrupo(existente.getIdGrupo());
		activo.setCreatedAt(existente.getCreatedAt());
		activo.setUpdatedAt(LocalDateTime.now());
		ActivoDetalle detalle = requestDto.getDetalle() == null ? null : detalleMapper.toDomain(requestDto.getDetalle());
		Activo guardado = activoUseCase.guardar(activo, detalle, sesion.usuario().getIdUsuarioTi());
		return enriquecerConDetalle(mapper.toResponseDto(guardado));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> eliminar(@PathVariable("id") int id) {
		activoUseCase.eliminar(id);
		return ResponseEntity.noContent().build();
	}

	private Map<Integer, String> nombresDeGrupo() {
		return grupoActivosUseCase.listarTodos().stream()
				.collect(Collectors.toMap(GrupoActivos::getIdGrupo, GrupoActivos::getNombre));
	}

	private static ActivoResponseDto conNombreDeGrupo(ActivoResponseDto responseDto, Map<Integer, String> nombresDeGrupo) {
		if (responseDto.getIdGrupo() != null) {
			responseDto.setNombreGrupo(nombresDeGrupo.get(responseDto.getIdGrupo()));
		}
		return responseDto;
	}

	private ActivoResponseDto enriquecerConDetalle(ActivoResponseDto responseDto) {
		activoUseCase.buscarDetalle(responseDto.getIdActivo())
				.ifPresent(detalle -> responseDto.setDetalle(detalleMapper.toResponseDto(detalle)));
		return responseDto;
	}

}
