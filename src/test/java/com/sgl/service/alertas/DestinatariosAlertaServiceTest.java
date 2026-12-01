package com.sgl.service.alertas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.corporate.CorporateGatewayTestConfig;
import com.sgl.model.Laboratorio;
import com.sgl.model.Unidade;
import com.sgl.model.Usuario;
import com.sgl.model.enums.PapelSistema;
import com.sgl.model.enums.Perfil;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.repository.LaboratorioRepository;
import com.sgl.repository.UnidadeRepository;
import com.sgl.repository.UsuarioRepository;

@SpringBootTest
@ActiveProfiles("test")
@Import(CorporateGatewayTestConfig.class)
@Transactional
class DestinatariosAlertaServiceTest {

    @Autowired private UnidadeRepository unidadeRepository;
    @Autowired private LaboratorioRepository laboratorioRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private DestinatariosAlertaService service;

    private Unidade unidade;
    private Unidade outraUnidade;

    @BeforeEach
    void setUp() {
        unidade = novaUnidade(920001);
        outraUnidade = novaUnidade(920002);
    }

    private Unidade novaUnidade(int codigo) {
        return unidadeRepository.saveAndFlush(Unidade.builder().nome("Unidade Alertas")
                .sigla("UA-" + UUID.randomUUID().toString().substring(0, 6)).codigoCorporativo(codigo).build());
    }

    private Usuario usuario(String nome, Unidade un, boolean ativo, SituacaoUsuario situacao, PapelSistema... papeis) {
        Usuario u = new Usuario();
        u.setNome(nome);
        // Perfil (legado) ainda é exigido pelo Usuario nos fixtures de teste.
        u.setPerfil(Perfil.GESTOR);
        u.substituirPapeis(Set.of(papeis));
        u.setUnidade(un);
        u.setAtivo(ativo);
        u.setSituacao(situacao);
        return usuarioRepository.saveAndFlush(u);
    }

    private Usuario gestor(String nome) {
        return usuario(nome, unidade, true, SituacaoUsuario.ATIVO, PapelSistema.GESTOR);
    }

    private Laboratorio lab(Usuario responsavel) {
        return laboratorioRepository.saveAndFlush(Laboratorio.builder().unidade(unidade)
                .nome("Lab Alertas").ativo(true).responsavel(responsavel).build());
    }

    @Test
    void responsavelAtivoRecebeOsAvisosDoLaboratorio() {
        Usuario resp = usuario("Resp", unidade, true, SituacaoUsuario.ATIVO);
        Usuario g = gestor("Gestor");

        DestinatariosAlerta d = service.resolver(lab(resp));

        assertFalse(d.semResponsavel());
        assertEquals(List.of(resp), d.doResponsavel());
        assertEquals(List.of(g), d.gestores());
    }

    @Test
    void semResponsavelAvisosVaoParaGestores() {
        Usuario g = gestor("Gestor");

        DestinatariosAlerta d = service.resolver(lab(null));

        assertTrue(d.semResponsavel());
        assertEquals(List.of(g), d.doResponsavel());
        assertEquals(List.of(g), d.gestores());
    }

    @Test
    void responsavelInativoContaComoSemResponsavel() {
        Usuario g = gestor("Gestor");
        Usuario inativo = usuario("Inativo", unidade, false, SituacaoUsuario.ATIVO);
        Usuario pendente = usuario("Pendente", unidade, true, SituacaoUsuario.PENDENTE_VINCULACAO);

        DestinatariosAlerta d1 = service.resolver(lab(inativo));
        DestinatariosAlerta d2 = service.resolver(lab(pendente));

        assertTrue(d1.semResponsavel());
        assertEquals(List.of(g), d1.doResponsavel());
        assertTrue(d2.semResponsavel());
        assertEquals(List.of(g), d2.doResponsavel());
    }

    @Test
    void gestorEAdministradorLocalDaUnidadeContam() {
        Usuario g = usuario("A Gestor", unidade, true, SituacaoUsuario.ATIVO, PapelSistema.GESTOR);
        Usuario al = usuario("B Local", unidade, true, SituacaoUsuario.ATIVO, PapelSistema.ADMINISTRADOR_LOCAL);
        // Dois papéis de gestão não duplicam o usuário.
        Usuario ambos = usuario("C Ambos", unidade, true, SituacaoUsuario.ATIVO,
                PapelSistema.GESTOR, PapelSistema.ADMINISTRADOR_LOCAL);

        DestinatariosAlerta d = service.resolver(lab(null));

        assertEquals(List.of(g, al, ambos), d.gestores());
    }

    @Test
    void administradorGeralDeOutraUnidadeNaoConta() {
        usuario("Geral", outraUnidade, true, SituacaoUsuario.ATIVO, PapelSistema.ADMINISTRADOR_GERAL);
        usuario("Geral aqui", unidade, true, SituacaoUsuario.ATIVO, PapelSistema.ADMINISTRADOR_GERAL);
        usuario("Gestor fora", outraUnidade, true, SituacaoUsuario.ATIVO, PapelSistema.GESTOR);

        DestinatariosAlerta d = service.resolver(lab(null));

        assertTrue(d.gestores().isEmpty());
        assertTrue(d.doResponsavel().isEmpty());
    }

    @Test
    void gestorPendenteOuInativoNaoConta() {
        usuario("Pendente", unidade, true, SituacaoUsuario.PENDENTE_VINCULACAO, PapelSistema.GESTOR);
        usuario("Inativo", unidade, false, SituacaoUsuario.ATIVO, PapelSistema.GESTOR);
        Usuario ok = gestor("Ok");

        DestinatariosAlerta d = service.resolver(lab(null));

        assertEquals(List.of(ok), d.gestores());
    }
}
