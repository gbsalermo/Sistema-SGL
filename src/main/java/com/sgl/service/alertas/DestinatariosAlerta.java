package com.sgl.service.alertas;

import java.util.List;

import com.sgl.model.Usuario;

/**
 * Who receives a laboratory's maintenance alerts. {@code doResponsavel} holds the responsável, or
 * the gestores when the lab has none (or the responsável is inactive); {@code gestores} is the
 * unit's management, used for escalation.
 */
public record DestinatariosAlerta(List<Usuario> doResponsavel, List<Usuario> gestores, boolean semResponsavel) {
}
