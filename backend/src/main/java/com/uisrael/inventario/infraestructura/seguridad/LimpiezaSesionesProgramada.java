package com.uisrael.inventario.infraestructura.seguridad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;

/** Borra periodicamente las sesiones vencidas para que la tabla no crezca sin limite. */
@Component
public class LimpiezaSesionesProgramada {

	private static final Logger log = LoggerFactory.getLogger(LimpiezaSesionesProgramada.class);

	private final IAuthUseCase authUseCase;

	public LimpiezaSesionesProgramada(IAuthUseCase authUseCase) {
		this.authUseCase = authUseCase;
	}

	@Scheduled(cron = "${app.auth.limpieza-cron}")
	public void limpiar() {
		int eliminadas = authUseCase.eliminarSesionesVencidas();
		if (eliminadas > 0) {
			log.info("Se eliminaron {} sesiones vencidas", eliminadas);
		}
	}

}
