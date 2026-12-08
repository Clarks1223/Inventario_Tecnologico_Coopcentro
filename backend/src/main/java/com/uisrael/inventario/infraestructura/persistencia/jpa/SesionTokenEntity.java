package com.uisrael.inventario.infraestructura.persistencia.jpa;

import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "sesiones_usuario_ti", indexes = {
		@Index(name = "ix_sesiones_usuario_ti_hash_renovacion_anterior", columnList = "hash_renovacion_anterior"),
		@Index(name = "ix_sesiones_usuario_ti_expira_renovacion", columnList = "expira_renovacion") })
public class SesionTokenEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_sesion")
	private long idSesion;

	// Al eliminar el acceso de un usuario TI se borran tambien sus sesiones.
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_usuario_ti", nullable = false, foreignKey = @ForeignKey(name = "fk_sesiones_usuario_ti_id_usuario_ti_usuarios_ti"))
	@OnDelete(action = OnDeleteAction.CASCADE)
	private UsuarioTiEntity usuarioTi;

	@Column(name = "hash_sesion", length = 64, unique = true, nullable = false)
	private String hashSesion;

	@Column(name = "hash_renovacion", length = 64, unique = true, nullable = false)
	private String hashRenovacion;

	@Column(name = "hash_renovacion_anterior", length = 64)
	private String hashRenovacionAnterior;

	@Column(name = "expira_sesion", nullable = false)
	private LocalDateTime expiraSesion;

	@Column(name = "expira_renovacion", nullable = false)
	private LocalDateTime expiraRenovacion;

	@Column(name = "expira_maxima", nullable = false)
	private LocalDateTime expiraMaxima;

	@Column(name = "fecha_creacion", nullable = false)
	private LocalDateTime fechaCreacion;

	@Column(name = "fecha_ultima_renovacion")
	private LocalDateTime fechaUltimaRenovacion;

	@Column(name = "revocada", nullable = false)
	private boolean revocada;

	@Column(name = "ip", length = 45)
	private String ip;

	@Column(name = "user_agent", length = 255)
	private String userAgent;

}
