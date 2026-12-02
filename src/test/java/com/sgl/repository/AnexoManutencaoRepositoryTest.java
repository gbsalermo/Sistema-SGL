package com.sgl.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.model.AnexoManutencao;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

/** Consultas de anexos com banco real (H2); tudo é desfeito ao fim de cada teste. */
@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class AnexoManutencaoRepositoryTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private EquipamentoRepository equipamentoRepository;
    @Autowired private ManutencaoEquipamentoRepository manutencaoRepository;
    @Autowired private AnexoManutencaoRepository anexoRepository;
    @Autowired private UsuarioRepository usuarioRepository;

    private ManutencaoEquipamento novaManutencao(int codigoUnidade) {
        Unidade unidade = unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Anexo")
                .sigla("UA-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(codigoUnidade).build());
        Laboratorio lab = laboratorioRepository.saveAndFlush(
                Laboratorio.builder().unidade(unidade).nome("Lab Anexo").ativo(true).build());
        Equipamento e = equipamentoRepository.saveAndFlush(Equipamento.builder().laboratorio(lab).nome("Estufa").build());
        // A manutenção exige quem a registrou.
        Usuario u = new Usuario();
        u.setNome("Registrador");
        u.setPerfil(Perfil.GESTOR); // perfil legado ainda exigido nos fixtures
        u.setUnidade(unidade);
        u.setAtivo(true);
        u.setSituacao(SituacaoUsuario.ATIVO);
        u = usuarioRepository.saveAndFlush(u);
        return manutencaoRepository.saveAndFlush(ManutencaoEquipamento.builder().equipamento(e).laboratorio(lab).registradoPor(u)
                .tipo(TipoManutencao.CORRETIVA).status(StatusManutencao.ABERTA).dataAbertura(LocalDate.now()).build());
    }

    private AnexoManutencao anexo(ManutencaoEquipamento m, String nome) {
        return anexoRepository.saveAndFlush(AnexoManutencao.builder().manutencao(m).nomeOriginal(nome)
                .contentType("application/pdf").tamanhoBytes(10L)
                .caminhoArmazenamento("2026/12/" + UUID.randomUUID() + ".pdf").build());
    }

    @Test
    void contaEListaAnexosDaManutencao() {
        ManutencaoEquipamento m = novaManutencao(920001);
        anexo(m, "laudo.pdf");
        anexo(m, "nota.pdf");

        assertEquals(2, anexoRepository.countByManutencaoId(m.getId()));
        assertEquals(2, anexoRepository.findByManutencaoIdOrderByEnviadoEmAsc(m.getId()).size());
    }

    @Test
    void naoAchaAnexoPorUnidadeErrada() {
        ManutencaoEquipamento m = novaManutencao(920002);
        AnexoManutencao a = anexo(m, "laudo.pdf");
        UUID unidade = m.getEquipamento().getLaboratorio().getUnidade().getPublicId();

        assertTrue(anexoRepository.findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(a.getPublicId(), unidade).isPresent());
        assertTrue(anexoRepository.findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(a.getPublicId(), UUID.randomUUID()).isEmpty());
    }
}
