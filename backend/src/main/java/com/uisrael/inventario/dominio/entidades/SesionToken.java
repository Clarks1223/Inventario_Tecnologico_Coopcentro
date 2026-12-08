package com.uisrael.inventario.dominio.entidades;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Sesion iniciada en la plataforma. Solo se guardan los hashes SHA-256 de los
 * tokens: el valor real viaja unicamente en las cookies del navegador.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SesionToken {

	private long idSesion;
	private int idUsuarioTi;
	private String hashSesion;
	private String hashRenovacion;
	/** Hash del token de renovacion anterior: permite detectar su reutilizacion. */
	private String hashRenovacionAnterior;
	private LocalDateTime expiraSesion;
	private LocalDateTime expiraRenovacion;
	/** Tope absoluto: pasado este momento la sesion ya no se puede renovar. */
	private LocalDateTime expiraMaxima;
	private LocalDateTime fechaCreacion;
	private LocalDateTime fechaUltimaRenovacion;
	private boolean revocada;
	private String ip;
	private String userAgent;

	public boolean sesionVigente(LocalDateTime ahora) {
		return !revocada && ahora.isBefore(expiraSesion);
	}

	public boolean renovacionVigente(LocalDateTime ahora) {
		return !revocada && ahora.isBefore(expiraRenovacion) && ahora.isBefore(expiraMaxima);
	}

}
