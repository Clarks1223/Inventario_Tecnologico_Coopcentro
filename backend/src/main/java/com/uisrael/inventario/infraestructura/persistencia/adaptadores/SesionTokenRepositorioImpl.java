package com.uisrael.inventario.infraestructura.persistencia.adaptadores;

import java.time.LocalDateTime;
import java.util.Optional;

import com.uisrael.inventario.dominio.entidades.SesionToken;
import com.uisrael.inventario.dominio.repositorios.ISesionTokenRepositorio;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.ISesionTokenJpaMapper;
import com.uisrael.inventario.infraestructura.repositorios.ISesionTokenJpaRepositorio;

public class SesionTokenRepositorioImpl implements ISesionTokenRepositorio {

	private final ISesionTokenJpaRepositorio jpaRepositorio;
	private final ISesionTokenJpaMapper entityMapper;

	public SesionTokenRepositorioImpl(ISesionTokenJpaRepositorio jpaRepositorio, ISesionTokenJpaMapper entityMapper) {
		this.jpaRepositorio = jpaRepositorio;
		this.entityMapper = entityMapper;
	}

	@Override
	public SesionToken guardar(SesionToken sesion) {
		return entityMapper.toDomain(jpaRepositorio.save(entityMapper.toEntity(sesion)));
	}

	@Override
	public Optional<SesionToken> buscarPorHashSesion(String hashSesion) {
		return jpaRepositorio.findByHashSesion(hashSesion).map(entityMapper::toDomain);
	}

	@Override
	public Optional<SesionToken> buscarPorHashRenovacion(String hashRenovacion) {
		return jpaRepositorio.findByHashRenovacion(hashRenovacion).map(entityMapper::toDomain);
	}

	@Override
	public Optional<SesionToken> buscarPorHashRenovacionAnterior(String hashRenovacion) {
		return jpaRepositorio.findFirstByHashRenovacionAnterior(hashRenovacion).map(entityMapper::toDomain);
	}

	@Override
	public void revocarTodasDeUsuario(int idUsuarioTi) {
		jpaRepositorio.revocarTodasDeUsuario(idUsuarioTi);
	}

	@Override
	public void revocarOtrasDeUsuario(int idUsuarioTi, long idSesionConservada) {
		jpaRepositorio.revocarOtrasDeUsuario(idUsuarioTi, idSesionConservada);
	}

	@Override
	public int eliminarVencidasAntesDe(LocalDateTime limite) {
		return jpaRepositorio.eliminarVencidasAntesDe(limite);
	}

}
