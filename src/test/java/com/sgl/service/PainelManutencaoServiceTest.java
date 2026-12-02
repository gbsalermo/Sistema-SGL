package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.sgl.dto.response.PainelManutencoesResponseDTO;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.SituacaoEquipamento;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.tenant.TenantContext;

/**
 * Testes do painel de manutenções. "Hoje" é fixo em 2026-11-30 (12:00 UTC) para as datas serem previsíveis.
 * O repositório é mockado: o que se prova aqui é a regra (escopo, filtro de situação e ordenação).
 */
@ExtendWith(MockitoExtension.class)
class PainelManutencaoServiceTest {

    private static final UUID UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID LAB_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID LAB_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID USUARIO_ID = UUID.fromString("00000000-0000-0000-0000-000000000006");

    @Mock
    private ManutencaoEquipamentoRepository manutencaoRepository;

    private PainelManutencaoService service;
    private Laboratorio labA;
    private Laboratorio labB;

    @BeforeEach
    void setUp() {
        TenantContext.definir(UNIDADE_ID);
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);
        service = new PainelManutencaoService(manutencaoRepository, clock);
        Unidade unidade = new Unidade();
        unidade.setPublicId(UNIDADE_ID);
        labA = lab(LAB_A, "Lab A", unidade);
        labB = lab(LAB_B, "Lab B", unidade);
    }

    @AfterEach
    void limpar() {
        TenantContext.limpar();
        SecurityContextHolder.clearContext();
    }

    private static Laboratorio lab(UUID id, String nome, Unidade unidade) {
        Laboratorio l = new Laboratorio();
        l.setPublicId(id);
        l.setNome(nome);
        l.setUnidade(unidade);
        return l;
    }

    private void logarComo(Set<PapelSistema> papeis, Set<UUID> labsResponsavel) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(USUARIO_ID, papeis, null, labsResponsavel, SituacaoUsuario.ATIVO, UNIDADE_ID),
                null, List.of()));
    }

    private ManutencaoEquipamento item(Laboratorio lab, String data, SituacaoEquipamento situacao) {
        Equipamento e = Equipamento.builder().id(10L).publicId(UUID.randomUUID()).laboratorio(lab)
                .nome("Balança").situacao(situacao).build();
        return ManutencaoEquipamento.builder().id(20L).publicId(UUID.randomUUID()).equipamento(e)
                .laboratorio(lab).tipo(TipoManutencao.PREVENTIVA).status(StatusManutencao.AGENDADA)
                .dataPrevista(LocalDate.parse(data)).build();
    }

    private void agenda(ManutencaoEquipamento... itens) {
        when(manutencaoRepository.findAgendaPendente(eq(UNIDADE_ID), any(),
                eq(List.of(StatusManutencao.AGENDADA, StatusManutencao.ABERTA)))).thenReturn(List.of(itens));
    }

    @Test
    void separaAtrasadasEProximas() {
        logarComo(Set.of(PapelSistema.GESTOR), Set.of());
        agenda(item(labA, "2026-11-29", SituacaoEquipamento.EM_USO),
                item(labA, "2026-12-15", SituacaoEquipamento.EM_USO),
                item(labA, "2027-03-01", SituacaoEquipamento.EM_USO));

        PainelManutencoesResponseDTO painel = service.montar(null);

        assertEquals(1, painel.getAtrasadas().size());
        assertEquals(-1L, painel.getAtrasadas().get(0).getDias());
        assertEquals(1, painel.getProximas().size());
        assertEquals(15L, painel.getProximas().get(0).getDias());
        assertEquals("Lab A", painel.getProximas().get(0).getLaboratorioNome());
    }

    @Test
    void responsavelSoVeSeuLaboratorio() {
        logarComo(Set.of(), Set.of(LAB_A));
        agenda(item(labA, "2026-12-01", SituacaoEquipamento.EM_USO),
                item(labB, "2026-12-02", SituacaoEquipamento.EM_USO));

        PainelManutencoesResponseDTO painel = service.montar(null);

        assertEquals(1, painel.getProximas().size());
        assertEquals(LAB_A, painel.getProximas().get(0).getLaboratorioId());
    }

    @Test
    void semPapelESemResponsabilidadeRecebeListasVazias() {
        logarComo(Set.of(), Set.of());
        agenda(item(labA, "2026-11-20", SituacaoEquipamento.EM_USO));

        PainelManutencoesResponseDTO painel = service.montar(null);

        assertTrue(painel.getAtrasadas().isEmpty());
        assertTrue(painel.getProximas().isEmpty());
    }

    @Test
    void ignoraEquipamentoBaixado() {
        logarComo(Set.of(PapelSistema.GESTOR), Set.of());
        agenda(item(labA, "2026-11-20", SituacaoEquipamento.INATIVO));

        PainelManutencoesResponseDTO painel = service.montar(null);

        assertTrue(painel.getAtrasadas().isEmpty());
        assertTrue(painel.getProximas().isEmpty());
    }

    @Test
    void gestaoVeUnidadeInteira() {
        logarComo(Set.of(PapelSistema.GESTOR), Set.of());
        agenda(item(labB, "2026-12-10", SituacaoEquipamento.EM_USO),
                item(labA, "2026-12-02", SituacaoEquipamento.EM_USO));

        PainelManutencoesResponseDTO painel = service.montar(null);

        // Dois laboratórios, e cada lista sai por data crescente.
        assertEquals(2, painel.getProximas().size());
        assertEquals(LocalDate.parse("2026-12-02"), painel.getProximas().get(0).getDataPrevista());
    }
}
