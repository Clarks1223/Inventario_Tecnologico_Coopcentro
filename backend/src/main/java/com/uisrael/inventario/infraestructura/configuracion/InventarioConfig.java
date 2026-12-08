package com.uisrael.inventario.infraestructura.configuracion;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.module.SimpleModule;

import com.uisrael.inventario.aplicacion.casosuso.entrada.IActaDocumentoUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IActaEntregaRecepcionUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IActivoDetalleUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IActivoUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IAuthUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.ICargoUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IEmpleadoUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IGrupoActivosUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IOficinaUseCase;
import com.uisrael.inventario.aplicacion.casosuso.entrada.IUsuarioTiUseCase;
import com.uisrael.inventario.aplicacion.casosuso.impl.ActaDocumentoUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.ActaEntregaRecepcionUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.ActivoDetalleUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.ActivoUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.AuthUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.CargoUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.EmpleadoUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.GrupoActivosUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.OficinaUseCaseImpl;
import com.uisrael.inventario.aplicacion.casosuso.impl.UsuarioTiUseCaseImpl;
import com.uisrael.inventario.dominio.correo.IEmailSender;
import com.uisrael.inventario.dominio.documentos.IActaPdfGenerador;
import com.uisrael.inventario.dominio.repositorios.IActaEntregaRecepcionRepositorio;
import com.uisrael.inventario.dominio.repositorios.IActivoDetalleRepositorio;
import com.uisrael.inventario.dominio.repositorios.IActivoRepositorio;
import com.uisrael.inventario.dominio.repositorios.ICargoRepositorio;
import com.uisrael.inventario.dominio.repositorios.IEmpleadoRepositorio;
import com.uisrael.inventario.dominio.repositorios.IGrupoActivosRepositorio;
import com.uisrael.inventario.dominio.repositorios.IOficinaRepositorio;
import com.uisrael.inventario.dominio.repositorios.ISesionTokenRepositorio;
import com.uisrael.inventario.dominio.repositorios.IUsuarioTiRepositorio;
import com.uisrael.inventario.dominio.valores.PoliticaSesion;
import com.uisrael.inventario.infraestructura.correo.GraphEmailSenderImpl;
import com.uisrael.inventario.infraestructura.documentos.ActaPdfGeneradorImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.ActaEntregaRecepcionRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.ActivoDetalleRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.ActivoRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.CargoRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.EmpleadoRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.GrupoActivosRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.OficinaRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.SesionTokenRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.adaptadores.UsuarioTiRepositorioImpl;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.IActaEntregaRecepcionJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.IActivoDetalleJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.IActivoJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.ICargoJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.IEmpleadoJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.IGrupoActivosJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.IOficinaJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.ISesionTokenJpaMapper;
import com.uisrael.inventario.infraestructura.persistencia.mapeadores.IUsuarioTiJpaMapper;
import com.uisrael.inventario.infraestructura.repositorios.IActaEntregaRecepcionJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.IActivoDetalleJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.IActivoJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.ICargoJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.IEmpleadoJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.IGrupoActivosJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.IOficinaJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.ISesionTokenJpaRepositorio;
import com.uisrael.inventario.infraestructura.repositorios.IUsuarioTiJpaRepositorio;

@Configuration
public class InventarioConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/**
	 * Recorta espacios en blanco al inicio/fin de todo String recibido en el
	 * cuerpo de las peticiones JSON, antes de que se ejecuten las validaciones
	 * (@NotBlank, @Size, @Pattern, etc.) y de que el valor llegue a persistirse.
	 */
	@Bean
	JacksonModule trimmingModule() {
		SimpleModule module = new SimpleModule();
		module.addDeserializer(String.class, new ValueDeserializer<String>() {
			@Override
			public String deserialize(JsonParser parser, DeserializationContext ctxt) throws JacksonException {
				String valor = parser.getValueAsString();
				return valor == null ? null : valor.trim();
			}
		});
		return module;
	}

	@Bean
	Clock clock() {
		return Clock.systemDefaultZone();
	}

	@Bean
	PoliticaSesion politicaSesion(@Value("${app.auth.sesion.duracion}") Duration duracionSesion,
			@Value("${app.auth.renovacion.duracion}") Duration ventanaRenovacion,
			@Value("${app.auth.sesion.duracion-maxima}") Duration duracionMaxima) {
		return new PoliticaSesion(duracionSesion, ventanaRenovacion, duracionMaxima);
	}

	@Bean
	ISesionTokenRepositorio sesionTokenRepositorio(ISesionTokenJpaRepositorio jpaRepositorio, ISesionTokenJpaMapper mapper) {
		return new SesionTokenRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IOficinaRepositorio oficinaRepositorio(IOficinaJpaRepositorio jpaRepositorio, IOficinaJpaMapper mapper) {
		return new OficinaRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IOficinaUseCase oficinaUseCase(IOficinaRepositorio repositorio) {
		return new OficinaUseCaseImpl(repositorio);
	}

	@Bean
	ICargoRepositorio cargoRepositorio(ICargoJpaRepositorio jpaRepositorio, ICargoJpaMapper mapper) {
		return new CargoRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	ICargoUseCase cargoUseCase(ICargoRepositorio repositorio) {
		return new CargoUseCaseImpl(repositorio);
	}

	@Bean
	IEmpleadoRepositorio empleadoRepositorio(IEmpleadoJpaRepositorio jpaRepositorio, IEmpleadoJpaMapper mapper) {
		return new EmpleadoRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IEmpleadoUseCase empleadoUseCase(IEmpleadoRepositorio repositorio, IOficinaRepositorio oficinaRepositorio,
			ICargoRepositorio cargoRepositorio, IActaEntregaRecepcionRepositorio actaEntregaRecepcionRepositorio) {
		return new EmpleadoUseCaseImpl(repositorio, oficinaRepositorio, cargoRepositorio, actaEntregaRecepcionRepositorio);
	}

	@Bean
	IActivoRepositorio activoRepositorio(IActivoJpaRepositorio jpaRepositorio, IActivoJpaMapper mapper) {
		return new ActivoRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IGrupoActivosRepositorio grupoActivosRepositorio(IGrupoActivosJpaRepositorio jpaRepositorio, IGrupoActivosJpaMapper mapper) {
		return new GrupoActivosRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IGrupoActivosUseCase grupoActivosUseCase(IGrupoActivosRepositorio repositorio, IActivoRepositorio activoRepositorio,
			IActaEntregaRecepcionRepositorio actaRepositorio, IEmpleadoRepositorio empleadoRepositorio) {
		return new GrupoActivosUseCaseImpl(repositorio, activoRepositorio, actaRepositorio, empleadoRepositorio);
	}

	@Bean
	IActivoDetalleRepositorio activoDetalleRepositorio(IActivoDetalleJpaRepositorio jpaRepositorio, IActivoDetalleJpaMapper mapper) {
		return new ActivoDetalleRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IActivoDetalleUseCase activoDetalleUseCase(IActivoDetalleRepositorio repositorio) {
		return new ActivoDetalleUseCaseImpl(repositorio);
	}

	@Bean
	IActivoUseCase activoUseCase(IActivoRepositorio repositorio, IActivoDetalleRepositorio detalleRepositorio,
			IOficinaRepositorio oficinaRepositorio, IActaEntregaRecepcionRepositorio actaRepositorio,
			IUsuarioTiRepositorio usuarioTiRepositorio) {
		return new ActivoUseCaseImpl(repositorio, detalleRepositorio, oficinaRepositorio, actaRepositorio,
				usuarioTiRepositorio);
	}

	@Bean
	IUsuarioTiRepositorio usuarioTiRepositorio(IUsuarioTiJpaRepositorio jpaRepositorio, IUsuarioTiJpaMapper mapper) {
		return new UsuarioTiRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IUsuarioTiUseCase usuarioTiUseCase(IUsuarioTiRepositorio repositorio, IEmpleadoRepositorio empleadoRepositorio, PasswordEncoder passwordEncoder) {
		return new UsuarioTiUseCaseImpl(repositorio, empleadoRepositorio, passwordEncoder);
	}

	@Bean
	IEmailSender emailSender(ObjectMapper objectMapper,
			@Value("${app.mail.ms-graph-tenant-id}") String tenantId,
			@Value("${app.mail.ms-graph-client-id}") String clientId,
			@Value("${app.mail.ms-graph-client-secret}") String clientSecret,
			@Value("${app.mail.ms-graph-sender-email}") String senderEmail,
			@Value("${app.mail.plantillas-dir:plantillas/correos}") String directorioPlantillas) {
		return new GraphEmailSenderImpl(objectMapper, tenantId, clientId, clientSecret, senderEmail,
				directorioPlantillas);
	}

	@Bean
	IAuthUseCase authUseCase(IUsuarioTiRepositorio usuarioTiRepositorio, IEmpleadoRepositorio empleadoRepositorio,
			ISesionTokenRepositorio sesionTokenRepositorio, PasswordEncoder passwordEncoder, IEmailSender emailSender,
			@Value("${app.frontend.base-url}") String frontendBaseUrl, PoliticaSesion politicaSesion, Clock clock) {
		return new AuthUseCaseImpl(usuarioTiRepositorio, empleadoRepositorio, sesionTokenRepositorio, passwordEncoder,
				emailSender, frontendBaseUrl, politicaSesion, clock);
	}

	@Bean
	IActaEntregaRecepcionRepositorio actaEntregaRecepcionRepositorio(IActaEntregaRecepcionJpaRepositorio jpaRepositorio, IActaEntregaRecepcionJpaMapper mapper) {
		return new ActaEntregaRecepcionRepositorioImpl(jpaRepositorio, mapper);
	}

	@Bean
	IActaEntregaRecepcionUseCase actaEntregaRecepcionUseCase(IActaEntregaRecepcionRepositorio repositorio, IActivoRepositorio activoRepositorio,
			IEmpleadoRepositorio empleadoRepositorio, IUsuarioTiRepositorio usuarioTiRepositorio,
			IActaDocumentoUseCase actaDocumentoUseCase, IGrupoActivosRepositorio grupoRepositorio) {
		return new ActaEntregaRecepcionUseCaseImpl(repositorio, activoRepositorio, empleadoRepositorio, usuarioTiRepositorio,
				actaDocumentoUseCase, grupoRepositorio);
	}

	@Bean
	IActaPdfGenerador actaPdfGenerador(@Value("${app.actas.plantillas-dir:plantillas/actas}") String directorioPlantillas) {
		return new ActaPdfGeneradorImpl(directorioPlantillas);
	}

	@Bean
	IActaDocumentoUseCase actaDocumentoUseCase(IActaEntregaRecepcionRepositorio actaRepositorio, IActivoRepositorio activoRepositorio,
			IActivoDetalleRepositorio activoDetalleRepositorio, IEmpleadoRepositorio empleadoRepositorio,
			ICargoRepositorio cargoRepositorio, IOficinaRepositorio oficinaRepositorio, IUsuarioTiRepositorio usuarioTiRepositorio,
			IActaPdfGenerador pdfGenerador,
			@Value("${app.actas.generadas-dir:actas-generadas}") String directorioActasGeneradas) {
		return new ActaDocumentoUseCaseImpl(actaRepositorio, activoRepositorio, activoDetalleRepositorio, empleadoRepositorio,
				cargoRepositorio, oficinaRepositorio, usuarioTiRepositorio, pdfGenerador, directorioActasGeneradas);
	}

}
