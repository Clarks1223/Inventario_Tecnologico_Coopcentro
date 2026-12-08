package com.uisrael.inventario.dominio.valores;

import java.time.Duration;

/**
 * Tiempos de vida de una sesion (configurables en application.properties).
 *
 * @param duracionSesion    cuanto dura el token de sesion desde que se emite
 * @param ventanaRenovacion tiempo extra, despues de vencer la sesion, en el que
 *                          todavia se puede renovar sin volver a iniciar sesion
 * @param duracionMaxima    tope absoluto desde el login; despues hay que
 *                          volver a iniciar sesion aunque se haya renovado
 */
public record PoliticaSesion(Duration duracionSesion, Duration ventanaRenovacion, Duration duracionMaxima) {

	public PoliticaSesion {
		if (duracionSesion == null || duracionSesion.isNegative() || duracionSesion.isZero()) {
			throw new IllegalArgumentException("La duracion de la sesion debe ser positiva");
		}
		if (ventanaRenovacion == null || ventanaRenovacion.isNegative()) {
			throw new IllegalArgumentException("La ventana de renovacion no puede ser negativa");
		}
		if (duracionMaxima == null || duracionMaxima.compareTo(duracionSesion) < 0) {
			throw new IllegalArgumentException("La duracion maxima no puede ser menor que la duracion de la sesion");
		}
	}

}
