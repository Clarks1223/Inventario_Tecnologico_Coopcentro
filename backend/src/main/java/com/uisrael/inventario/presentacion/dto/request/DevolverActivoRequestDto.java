package com.uisrael.inventario.presentacion.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DevolverActivoRequestDto {

	private String motivo;

	/** Comentario opcional que sale impreso en el acta de recepcion. */
	@Size(max = 100, message = "no debe superar 100 caracteres")
	private String observacion;

}
