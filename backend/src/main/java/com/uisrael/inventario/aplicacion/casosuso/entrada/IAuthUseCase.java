package com.uisrael.inventario.aplicacion.casosuso.entrada;

import java.util.Optional;

import com.uisrael.inventario.dominio.entidades.SesionActiva;
import com.uisrael.inventario.dominio.entidades.SesionIniciada;

public interface IAuthUseCase {
	SesionIniciada iniciarSesion(String correo, String contrasena, String ip, String userAgent);
	Optional<SesionActiva> validarSesion(String tokenSesion);
	SesionIniciada renovarSesion(String tokenRenovacion);
	void cerrarSesion(String tokenSesion, String tokenRenovacion);
	void cerrarOtrasSesiones(int idUsuarioTi, long idSesionActual);
	int eliminarSesionesVencidas();
	void solicitarRecuperacion(String correo);
	void restablecerContrasena(String token, String contrasenaNueva, String confirmarContrasenaNueva);
}
