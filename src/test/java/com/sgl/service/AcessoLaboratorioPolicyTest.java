package com.sgl.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sgl.model.Laboratorio;
import com.sgl.model.enums.CategoriaCargo;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;

class AcessoLaboratorioPolicyTest {

    // O repositório é simulado: só ele responde se a pessoa é membro do laboratório.
    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final AcessoLaboratorioPolicy policy = new AcessoLaboratorioPolicy(usuarioRepository);
    private final Laboratorio lab = Laboratorio.builder().publicId(UUID.randomUUID()).build();

    /** Limpa a sessão simulada para um teste não vazar usuário para o próximo. */
    @AfterEach
    void limparSessao() {
        SecurityContextHolder.clearContext();
    }

    /** Coloca na sessão um usuário com os papéis e laboratórios indicados. */
    private AuthenticatedUser autenticar(CategoriaCargo categoria, Set<PapelSistema> papeis, Set<UUID> laboratorios) {
        AuthenticatedUser usuario = new AuthenticatedUser(UUID.randomUUID(), papeis, categoria, laboratorios,
                SituacaoUsuario.ATIVO, UUID.randomUUID());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(usuario, null, List.of()));
        return usuario;
    }

    @Test
    void gestaoPodeGerirQualquerLaboratorio() {
        for (PapelSistema papel : List.of(PapelSistema.GESTOR, PapelSistema.ADMINISTRADOR_LOCAL,
                PapelSistema.ADMINISTRADOR_GERAL)) {
            autenticar(CategoriaCargo.ANALISTA, Set.of(papel), Set.of());
            assertThat(policy.podeGerir(lab)).as(papel.name()).isTrue();
        }
    }

    @Test
    void responsavelPodeGerirSeuLaboratorio() {
        autenticar(CategoriaCargo.TECNICO, Set.of(), Set.of(lab.getPublicId()));
        assertThat(policy.podeGerir(lab)).isTrue();
    }

    @Test
    void responsavelDeOutroLaboratorioNaoPodeGerir() {
        autenticar(CategoriaCargo.TECNICO, Set.of(), Set.of(UUID.randomUUID()));
        assertThat(policy.podeGerir(lab)).isFalse();
        assertThatThrownBy(() -> policy.exigirPodeGerir(lab))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Somente o responsável pelo laboratório ou a gestão da unidade podem alterar os equipamentos.");
    }

    @Test
    void semPapelESemResponsabilidadeNaoPodeGerir() {
        autenticar(CategoriaCargo.PESQUISADOR, Set.of(), Set.of());
        assertThat(policy.podeGerir(lab)).isFalse();
    }

    // ---- Leitura (podeVer): gestão, responsável ou membro do laboratório ----

    @Test
    void gestaoVeQualquerLaboratorioSemConsultarOBanco() {
        autenticar(CategoriaCargo.ANALISTA, Set.of(PapelSistema.GESTOR), Set.of());
        assertThat(policy.podeVer(lab.getPublicId())).isTrue();
        // A gestão já está na sessão: não precisa perguntar ao banco se é membro.
        verify(usuarioRepository, never()).existsByPublicIdAndLaboratoriosPublicId(any(), any());
    }

    @Test
    void responsavelVeSeuLaboratorio() {
        autenticar(CategoriaCargo.TECNICO, Set.of(), Set.of(lab.getPublicId()));
        assertThat(policy.podeVer(lab.getPublicId())).isTrue();
    }

    @Test
    void membroVeSeuLaboratorioMasNaoPodeGerir() {
        AuthenticatedUser membro = autenticar(CategoriaCargo.PESQUISADOR, Set.of(), Set.of());
        when(usuarioRepository.existsByPublicIdAndLaboratoriosPublicId(membro.publicId(), lab.getPublicId()))
                .thenReturn(true);

        assertThat(policy.podeVer(lab.getPublicId())).isTrue();
        assertThat(policy.podeGerir(lab)).isFalse();
    }

    @Test
    void quemNaoEDoLaboratorioNaoVe() {
        autenticar(CategoriaCargo.PESQUISADOR, Set.of(), Set.of(UUID.randomUUID()));
        // O mock devolve false por padrão: a pessoa não é membro deste laboratório.
        assertThat(policy.podeVer(lab.getPublicId())).isFalse();
        assertThatThrownBy(() -> policy.exigirPodeVer(lab))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Você só pode ver os equipamentos dos laboratórios em que trabalha.");
    }
}
