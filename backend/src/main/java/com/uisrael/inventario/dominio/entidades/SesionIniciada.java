package com.uisrael.inventario.dominio.entidades;

import java.time.LocalDateTime;

/**
 * Resultado de iniciar o renovar una sesion. Los tokens van en claro solo en
 * este objeto, para que la capa web los escriba en las cookies.
 */
public record SesionIniciada(SesionUsuario usuario, String tokenSesion, String tokenRenovacion,
		LocalDateTime expiraSesion, LocalDateTime expiraRenovacion) {
}
