package com.uisrael.inventario.dominio.excepciones;

/** La sesion no existe, vencio o fue revocada: hay que volver a iniciar sesion. */
public class SesionInvalidaException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public SesionInvalidaException(String mensaje) {
		super(mensaje);
	}

}
