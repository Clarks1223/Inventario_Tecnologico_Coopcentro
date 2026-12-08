package com.uisrael.inventario.dominio.entidades;

/** Resultado de validar el token de una peticion: la sesion y su usuario. */
public record SesionActiva(long idSesion, SesionUsuario usuario) {
}
