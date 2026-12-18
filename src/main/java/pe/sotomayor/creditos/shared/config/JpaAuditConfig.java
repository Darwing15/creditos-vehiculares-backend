package pe.sotomayor.creditos.shared.config;

import org.springframework.context.annotation.Configuration;

import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import pe.sotomayor.creditos.shared.persistence.BaseEntity;

/**
 * Configuracion de auditoria automatica para entidades JPA.
 *
 * <p>
 * Habilita el mecanismo de Spring Data JPA Auditing,
 * permitiendo completar automaticamente los campos definidos
 * en {@link BaseEntity}
 * como fechas de creacion, modificacion y usuarios responsables.
 * </p>
 *
 * @author DarwinG
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditConfig {

}
