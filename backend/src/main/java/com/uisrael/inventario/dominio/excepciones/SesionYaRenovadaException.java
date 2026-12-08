package com.uisrael.inventario.dominio.excepciones;

/**
 * Se presento un token de renovacion que otra pestana acaba de rotar. No es un
 * robo: el navegador ya tiene las cookies nuevas y basta con reintentar.
 */
public class SesionYaRenovadaException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SesionYaRenovadaException(String mensaje) {
		super(mensaje);
	}

}
