package com.sgl.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.sgl.dto.response.AnexoManutencaoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.AnexoManutencao;
import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.CategoriaCargo;
import com.sgl.model.enums.SituacaoUsuario;
import com.sgl.repository.AnexoManutencaoRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.AuthenticatedUser;
import com.sgl.service.anexos.AnexoDownload;
import com.sgl.service.anexos.ArmazenamentoAnexos;
import com.sgl.tenant.TenantContext;

/**
 * Testes de {@link AnexoManutencaoService}. Repositórios e política de acesso são mockados; o
 * armazenamento é o real, numa pasta temporária, para conferir o que fica (ou não) no disco.
 */
@ExtendWith(MockitoExtension.class)
class AnexoManutencaoServiceTest {

    private static final UUID UNIDADE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MANUT_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final byte[] PDF = "%PDF-1.7 laudo".getBytes(StandardCharsets.US_ASCII);

    @Mock private AnexoManutencaoRepository anexoRepository;
    @Mock private ManutencaoEquipamentoRepository manutencaoRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private AcessoLaboratorioPolicy acessoPolicy;

    @TempDir Path pasta;

    private AnexoManutencaoService service;
    private ManutencaoEquipamento manutencao;
    private Laboratorio laboratorio;

    @BeforeEach
    void setUp() {
        TenantContext.definir(UNIDADE_ID);
        AuthenticatedUser usuario = new AuthenticatedUser(UUID.randomUUID(), Set.of(), CategoriaCargo.TECNICO,
                Set.of(), SituacaoUsuario.ATIVO, UNIDADE_ID);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(usuario, null, List.of()));
        service = new AnexoManutencaoService(anexoRepository, manutencaoRepository, usuarioRepository, acessoPolicy,
                new ArmazenamentoAnexos(pasta.toString()));
        laboratorio = new Laboratorio();
        laboratorio.setPublicId(UUID.randomUUID());
        Equipamento equipamento = Equipamento.builder().id(10L).laboratorio(laboratorio).nome("Estufa").build();
        manutencao = ManutencaoEquipamento.builder().id(20L).publicId(MANUT_ID).equipamento(equipamento)
                .laboratorio(laboratorio).build();
    }

    @AfterEach
    void limpar() {
        TenantContext.limpar();
        SecurityContextHolder.clearContext();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void manutencaoExiste() {
        when(manutencaoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(MANUT_ID, UNIDADE_ID))
                .thenReturn(Optional.of(manutencao));
    }

    private long arquivosNoDisco() throws Exception {
        try (Stream<Path> s = Files.walk(pasta)) {
            return s.filter(Files::isRegularFile).count();
        }
    }

    private AnexoManutencao anexoSalvo(String caminho) {
        return AnexoManutencao.builder().id(1L).publicId(UUID.randomUUID()).manutencao(manutencao)
                .nomeOriginal("laudo.pdf").contentType("application/pdf").tamanhoBytes((long) PDF.length)
                .caminhoArmazenamento(caminho).build();
    }

    @Test
    void membroNaoEnviaAnexo() throws Exception {
        manutencaoExiste();
        doThrow(new AccessDeniedException("negado")).when(acessoPolicy).exigirPodeGerir(laboratorio);

        assertThrows(AccessDeniedException.class,
                () -> service.enviar(MANUT_ID, new MockMultipartFile("arquivo", "laudo.pdf", "application/pdf", PDF)));
        assertEquals(0, arquivosNoDisco());
        verify(anexoRepository, never()).save(any());
    }

    @Test
    void enviaPdfEGravaArquivoERegistro() throws Exception {
        manutencaoExiste();
        when(anexoRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AnexoManutencaoResponseDTO r = service.enviar(MANUT_ID,
                new MockMultipartFile("arquivo", "laudo técnico.pdf", "application/octet-stream", PDF));

        assertEquals("laudo técnico.pdf", r.nomeOriginal());
        // O content type gravado é o detectado pelo conteúdo, não o que o navegador mandou.
        assertEquals("application/pdf", r.contentType());
        assertEquals(1, arquivosNoDisco());
    }

    @Test
    void membroListaEBaixa() throws Exception {
        manutencaoExiste();
        when(anexoRepository.findByManutencaoIdOrderByEnviadoEmAsc(20L)).thenReturn(List.of(anexoSalvo("x.pdf")));
        assertEquals(1, service.listar(MANUT_ID).size());
        verify(acessoPolicy).exigirPodeVer(laboratorio);

        Path arquivo = pasta.resolve("2026/12/a.pdf");
        Files.createDirectories(arquivo.getParent());
        Files.write(arquivo, PDF);
        AnexoManutencao anexo = anexoSalvo("2026/12/a.pdf");
        when(anexoRepository.findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(anexo.getPublicId(), UNIDADE_ID))
                .thenReturn(Optional.of(anexo));

        AnexoDownload download = service.baixar(anexo.getPublicId());

        assertArrayEquals(PDF, download.conteudo().getInputStream().readAllBytes());
        assertEquals("laudo.pdf", download.nomeOriginal());
    }

    @Test
    void arquivoDisfarcadoEhRecusadoSemGravarNada() throws Exception {
        manutencaoExiste();
        byte[] exe = "MZ\u0090\u0000 executavel".getBytes(StandardCharsets.ISO_8859_1);

        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> service.enviar(MANUT_ID, new MockMultipartFile("arquivo", "laudo.pdf", "application/pdf", exe)));

        assertEquals("Tipo de arquivo não permitido. Envie PDF, JPG ou PNG.", erro.getMessage());
        assertEquals(0, arquivosNoDisco());
        verify(anexoRepository, never()).save(any());
    }

    @Test
    void arquivoVazioERecusado() {
        manutencaoExiste();
        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> service.enviar(MANUT_ID, new MockMultipartFile("arquivo", "vazio.pdf", "application/pdf", new byte[0])));
        assertEquals("O arquivo está vazio.", erro.getMessage());
    }

    @Test
    void arquivoAcimaDeDezMegasERecusado() {
        manutencaoExiste();
        byte[] grande = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(PDF, 0, grande, 0, PDF.length);
        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> service.enviar(MANUT_ID, new MockMultipartFile("arquivo", "grande.pdf", "application/pdf", grande)));
        assertEquals("O arquivo passa de 10 MB.", erro.getMessage());
    }

    @Test
    void vigesimoPrimeiroAnexoERecusado() {
        manutencaoExiste();
        when(anexoRepository.countByManutencaoId(20L)).thenReturn(20L);
        BusinessRuleException erro = assertThrows(BusinessRuleException.class,
                () -> service.enviar(MANUT_ID, new MockMultipartFile("arquivo", "laudo.pdf", "application/pdf", PDF)));
        assertEquals("Esta manutenção já tem 20 anexos.", erro.getMessage());
    }

    @Test
    void falhaAoSalvarNoBancoApagaOArquivo() throws Exception {
        manutencaoExiste();
        when(anexoRepository.save(any())).thenThrow(new IllegalStateException("banco fora"));

        assertThrows(IllegalStateException.class,
                () -> service.enviar(MANUT_ID, new MockMultipartFile("arquivo", "laudo.pdf", "application/pdf", PDF)));
        assertEquals(0, arquivosNoDisco());
    }

    @Test
    void removerApagaOArquivoSoDepoisDoCommit() throws Exception {
        Path arquivo = pasta.resolve("2026/12/b.pdf");
        Files.createDirectories(arquivo.getParent());
        Files.write(arquivo, PDF);
        AnexoManutencao anexo = anexoSalvo("2026/12/b.pdf");
        when(anexoRepository.findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(anexo.getPublicId(), UNIDADE_ID))
                .thenReturn(Optional.of(anexo));
        TransactionSynchronizationManager.initSynchronization();

        service.remover(anexo.getPublicId());

        verify(anexoRepository).delete(anexo);
        verify(acessoPolicy).exigirPodeGerir(laboratorio);
        assertTrue(Files.exists(arquivo), "o arquivo não pode sumir antes do commit");
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertTrue(Files.notExists(arquivo));
    }

    @Test
    void anexoDeOutraUnidadeDa404() {
        UUID id = UUID.randomUUID();
        when(anexoRepository.findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(id, UNIDADE_ID))
                .thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.baixar(id));
    }

    @Test
    void arquivoSumidoDoDiscoDa404() {
        AnexoManutencao anexo = anexoSalvo("2026/12/sumiu.pdf");
        when(anexoRepository.findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(anexo.getPublicId(), UNIDADE_ID))
                .thenReturn(Optional.of(anexo));
        ResourceNotFoundException erro = assertThrows(ResourceNotFoundException.class, () -> service.baixar(anexo.getPublicId()));
        assertEquals("Arquivo do anexo não encontrado.", erro.getMessage());
    }
}
