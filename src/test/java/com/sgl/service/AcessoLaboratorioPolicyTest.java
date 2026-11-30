package com.sgl.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import com.sgl.security.AuthenticatedUser;

class AcessoLaboratorioPolicyTest {

    private final AcessoLaboratorioPolicy policy = new AcessoLaboratorioPolicy();
    private final Laboratorio lab = Laboratorio.builder().publicId(UUID.randomUUID()).build();

    /** Limpa a sessão simulada para um teste não vazar usuário para o próximo. */
    @AfterEach
    void limparSessao() {
        SecurityContextHolder.clearContext();
    }

    /** Coloca na sessão um usuário com os papéis e laboratórios indicados. */
    private void autenticar(CategoriaCargo categoria, Set<PapelSistema> papeis, Set<UUID> laboratorios) {
        AuthenticatedUser usuario = new AuthenticatedUser(UUID.randomUUID(), papeis, categoria, laboratorios,
                SituacaoUsuario.ATIVO, UUID.randomUUID());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(usuario, null, List.of()));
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
}
