package com.sgl.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import com.sgl.model.Laboratorio;
import com.sgl.security.AuthenticatedUser;
import com.sgl.security.CurrentUser;
import com.sgl.security.PapelPolicy;

/**
 * Regra de quem pode alterar os equipamentos (e suas manutenções) de um laboratório.
 *
 * <p>Podem: a gestão (GESTOR, ADMINISTRADOR_LOCAL ou ADMINISTRADOR_GERAL) e o responsável
 * pelo laboratório. A responsabilidade é lida da sessão atual a cada chamada, então quem
 * deixou de ser responsável perde o acesso assim que a sessão é refeita.
 */
@Component
public class AcessoLaboratorioPolicy {

    /** Devolve true se o usuário da sessão pode gerir os equipamentos do laboratório. */
    public boolean podeGerir(Laboratorio lab) {
        AuthenticatedUser ator = CurrentUser.get();
        return PapelPolicy.isGestao(ator.papeis()) || ator.isResponsavelPor(lab.getPublicId());
    }

    /** Igual a {@link #podeGerir}, mas lança 403 (AccessDeniedException) quando não pode. */
    public void exigirPodeGerir(Laboratorio lab) {
        if (!podeGerir(lab)) {
            throw new AccessDeniedException(
                    "Somente o responsável pelo laboratório ou a gestão da unidade podem alterar os equipamentos.");
        }
    }
}
