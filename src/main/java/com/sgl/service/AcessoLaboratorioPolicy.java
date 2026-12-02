package com.sgl.service;

import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import com.sgl.model.Laboratorio;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.security.CurrentUser;
import com.sgl.security.PapelPolicy;

import lombok.RequiredArgsConstructor;

/**
 * Regras de quem pode VER e quem pode ALTERAR os equipamentos (e suas manutenções) de um laboratório.
 *
 * <p>Alterar: a gestão (GESTOR, ADMINISTRADOR_LOCAL ou ADMINISTRADOR_GERAL) e o responsável
 * pelo laboratório. A responsabilidade é lida da sessão atual a cada chamada, então quem
 * deixou de ser responsável perde o acesso assim que a sessão é refeita.
 *
 * <p>Ver: quem pode alterar e, além deles, os membros do laboratório (tabela usuario_laboratorios).
 * Cada pessoa vê só os equipamentos dos laboratórios em que trabalha; antes, qualquer usuário
 * da unidade via todos.
 */
@Component
@RequiredArgsConstructor
public class AcessoLaboratorioPolicy {

    private final UsuarioRepository usuarioRepository;

    /** Devolve true se o usuário da sessão pode gerir os equipamentos do laboratório. */
    public boolean podeGerir(Laboratorio lab) {
        return podeGerir(CurrentUser.get(), lab.getPublicId());
    }

    /** Igual a {@link #podeGerir}, mas lança 403 (AccessDeniedException) quando não pode. */
    public void exigirPodeGerir(Laboratorio lab) {
        if (!podeGerir(lab)) {
            throw new AccessDeniedException(
                    "Somente o responsável pelo laboratório ou a gestão da unidade podem alterar os equipamentos.");
        }
    }

    /**
     * Devolve true se o usuário da sessão pode ver os equipamentos do laboratório.
     * Recebe o UUID público porque a listagem chega só com o id do laboratório.
     */
    public boolean podeVer(UUID laboratorioPublicId) {
        AuthenticatedUser ator = CurrentUser.get();
        // Primeiro o que já está na sessão (sem ir ao banco); só então consulta o vínculo de membro.
        return podeGerir(ator, laboratorioPublicId)
                || usuarioRepository.existsByPublicIdAndLaboratoriosPublicId(ator.publicId(), laboratorioPublicId);
    }

    /** Igual a {@link #podeVer}, mas lança 403 (AccessDeniedException) quando não pode. */
    public void exigirPodeVer(UUID laboratorioPublicId) {
        if (!podeVer(laboratorioPublicId)) {
            throw new AccessDeniedException(
                    "Você só pode ver os equipamentos dos laboratórios em que trabalha.");
        }
    }

    /** Atalho para quando já temos a entidade do laboratório. */
    public void exigirPodeVer(Laboratorio lab) {
        exigirPodeVer(lab.getPublicId());
    }

    private static boolean podeGerir(AuthenticatedUser ator, UUID laboratorioPublicId) {
        return PapelPolicy.isGestao(ator.papeis()) || ator.isResponsavelPor(laboratorioPublicId);
    }
}
