package com.uisrael.inventario.aplicacion.casosuso.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.uisrael.inventario.dominio.entidades.SesionToken;
import com.uisrael.inventario.dominio.repositorios.ISesionTokenRepositorio;

/** Repositorio en memoria con el mismo comportamiento que el adaptador JPA. */
public class SesionesEnMemoria implements ISesionTokenRepositorio {
	final List<SesionToken> todas = new ArrayList<>();
	private long secuencia = 0;

	public List<SesionToken> todas() {
		return todas;
	}

	public SesionToken unica() {
		assertEquals(1, todas.size());
		return todas.get(0);
	}

	@Override
	public SesionToken guardar(SesionToken sesion) {
		if (sesion.getIdSesion() == 0) {
			sesion.setIdSesion(++secuencia);
			todas.add(sesion);
		}
		return sesion;
	}

	@Override
	public Optional<SesionToken> buscarPorHashSesion(String hashSesion) {
		return todas.stream().filter(s -> hashSesion.equals(s.getHashSesion())).findFirst();
	}

	@Override
	public Optional<SesionToken> buscarPorHashRenovacion(String hashRenovacion) {
		return todas.stream().filter(s -> hashRenovacion.equals(s.getHashRenovacion())).findFirst();
	}

	@Override
	public Optional<SesionToken> buscarPorHashRenovacionAnterior(String hashRenovacion) {
		return todas.stream().filter(s -> hashRenovacion.equals(s.getHashRenovacionAnterior())).findFirst();
	}

	@Override
	public void revocarTodasDeUsuario(int idUsuarioTi) {
		todas.stream().filter(s -> s.getIdUsuarioTi() == idUsuarioTi).forEach(s -> s.setRevocada(true));
	}

	@Override
	public void revocarOtrasDeUsuario(int idUsuarioTi, long idSesionConservada) {
		todas.stream().filter(s -> s.getIdUsuarioTi() == idUsuarioTi && s.getIdSesion() != idSesionConservada)
				.forEach(s -> s.setRevocada(true));
	}

	@Override
	public int eliminarVencidasAntesDe(LocalDateTime limite) {
		int antes = todas.size();
		todas.removeIf(s -> s.getExpiraRenovacion().isBefore(limite));
		return antes - todas.size();
	}
}
