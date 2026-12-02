package com.sgl.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.Unidade;

/**
 * Testes do EquipamentoRepository com H2 (perfil "test"), sem mocks.
 * Foco: o isolamento por unidade (tenant) e a unicidade do patrimônio.
 */
@DataJpaTest
@ActiveProfiles("test")
class EquipamentoRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private EquipamentoRepository repo;

    private Unidade unidade(String sigla) {
        return em.persistAndFlush(Unidade.builder().nome("Unidade " + sigla).sigla(sigla).build());
    }

    private Laboratorio lab(Unidade u, String nome) {
        return em.persistAndFlush(Laboratorio.builder().unidade(u).nome(nome).ativo(true).build());
    }

    private Equipamento equip(Laboratorio lab, String nome, String patrimonio) {
        return em.persistAndFlush(Equipamento.builder().laboratorio(lab).nome(nome).patrimonio(patrimonio).build());
    }

    @Test
    void listaSoEquipamentosDoLaboratorioDaUnidade() {
        Unidade u1 = unidade("E1");
        Unidade u2 = unidade("E2");
        Laboratorio labA = lab(u1, "Lab A");
        Laboratorio labB = lab(u2, "Lab B");
        equip(labA, "Centrífuga", null);
        equip(labA, "Autoclave", null);
        equip(labB, "Estufa", null);

        var lista = repo.findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(
                labA.getPublicId(), u1.getPublicId());
        assertThat(lista).extracting(Equipamento::getNome).containsExactly("Autoclave", "Centrífuga");
        // Lab B pertence à unidade 2: consultar com a unidade 1 não pode devolver nada.
        assertThat(repo.findByLaboratorioPublicIdAndLaboratorioUnidadePublicIdOrderByNomeAsc(
                labB.getPublicId(), u1.getPublicId())).isEmpty();
    }

    @Test
    void detectaPatrimonioDuplicadoSemDiferenciarMaiusculas() {
        Unidade u1 = unidade("E3");
        Unidade u2 = unidade("E4");
        equip(lab(u1, "Lab C"), "Centrífuga", "PT-001");

        assertThat(repo.existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
                "pt-001", u1.getPublicId(), UUID.randomUUID())).isTrue();
        assertThat(repo.existsByPatrimonioIgnoreCaseAndLaboratorioUnidadePublicIdAndPublicIdNot(
                "pt-001", u2.getPublicId(), UUID.randomUUID())).isFalse();
    }

    // Relatório: sem laboratório traz a unidade inteira (ordenada por laboratório e nome);
    // com laboratório, só ele; outra unidade nunca aparece.
    @Test
    void findParaRelatorioFiltraUnidadeELaboratorio() {
        Unidade u1 = unidade("R1");
        Unidade u2 = unidade("R2");
        Laboratorio labA = lab(u1, "Lab A");
        Laboratorio labB = lab(u1, "Lab B");
        equip(labB, "Estufa", null);
        equip(labA, "Centrífuga", null);
        equip(lab(u2, "Lab C"), "Autoclave", null);

        assertThat(repo.findParaRelatorio(u1.getPublicId(), null))
                .extracting(Equipamento::getNome).containsExactly("Centrífuga", "Estufa");
        assertThat(repo.findParaRelatorio(u1.getPublicId(), labB.getPublicId()))
                .extracting(Equipamento::getNome).containsExactly("Estufa");
    }
}
