package com.uisrael.inventario.dominio.repositorios;

import java.time.LocalDateTime;
import java.util.Optional;

import com.uisrael.inventario.dominio.entidades.SesionToken;

public interface ISesionTokenRepositorio {
	SesionToken guardar(SesionToken sesion);
	Optional<SesionToken> buscarPorHashSesion(String hashSesion);
	Optional<SesionToken> buscarPorHashRenovacion(String hashRenovacion);
	Optional<SesionToken> buscarPorHashRenovacionAnterior(String hashRenovacion);
	void revocarTodasDeUsuario(int idUsuarioTi);
	void revocarOtrasDeUsuario(int idUsuarioTi, long idSesionConservada);
	int eliminarVencidasAntesDe(LocalDateTime limite);
}
