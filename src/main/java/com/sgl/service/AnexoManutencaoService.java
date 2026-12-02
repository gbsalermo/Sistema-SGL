package com.sgl.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.sgl.dto.response.AnexoManutencaoResponseDTO;
import com.sgl.exception.BusinessRuleException;
import com.sgl.exception.ResourceNotFoundException;
import com.sgl.model.AnexoManutencao;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.repository.AnexoManutencaoRepository;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.UsuarioRepository;
import com.sgl.security.CurrentUser;
import com.sgl.service.anexos.AnexoDownload;
import com.sgl.service.anexos.ArmazenamentoAnexos;
import com.sgl.service.anexos.TipoArquivoAnexo;
import com.sgl.tenant.TenantContext;

import lombok.RequiredArgsConstructor;

/**
 * Anexos das manutenções (certificados, laudos, notas).
 *
 * <p>Quem pode: enviar e remover, a gestão e o responsável pelo laboratório (mesma regra de alterar
 * a manutenção); listar e baixar, também os membros do laboratório.
 *
 * <p>Arquivo e registro andam juntos: o arquivo é gravado antes do registro e apagado se o banco
 * falhar; na remoção, o registro sai primeiro e o arquivo só depois do commit (se a transação
 * desfizer a remoção, o arquivo continua lá).
 */
@Service
@RequiredArgsConstructor
public class AnexoManutencaoService {

    static final long TAMANHO_MAXIMO = 10L * 1024 * 1024; // 10 MB
    static final int MAXIMO_POR_MANUTENCAO = 20;

    private final AnexoManutencaoRepository anexoRepository;
    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AcessoLaboratorioPolicy acessoPolicy;
    private final ArmazenamentoAnexos armazenamento;

    @Transactional(readOnly = true)
    public List<AnexoManutencaoResponseDTO> listar(UUID manutencaoId) {
        ManutencaoEquipamento manutencao = buscarManutencao(manutencaoId);
        acessoPolicy.exigirPodeVer(manutencao.getEquipamento().getLaboratorio());
        return anexoRepository.findByManutencaoIdOrderByEnviadoEmAsc(manutencao.getId()).stream()
                .map(AnexoManutencaoService::paraResposta)
                .toList();
    }

    @Transactional
    public AnexoManutencaoResponseDTO enviar(UUID manutencaoId, MultipartFile arquivo) {
        ManutencaoEquipamento manutencao = buscarManutencao(manutencaoId);
        acessoPolicy.exigirPodeGerir(manutencao.getEquipamento().getLaboratorio());

        if (arquivo == null || arquivo.isEmpty()) {
            throw new BusinessRuleException("O arquivo está vazio.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new BusinessRuleException("O arquivo passa de 10 MB.");
        }
        if (anexoRepository.countByManutencaoId(manutencao.getId()) >= MAXIMO_POR_MANUTENCAO) {
            throw new BusinessRuleException("Esta manutenção já tem " + MAXIMO_POR_MANUTENCAO + " anexos.");
        }
        // O tipo vem do conteúdo (primeiros bytes), não do nome nem do que o navegador declarou.
        TipoArquivoAnexo tipo = TipoArquivoAnexo.detectar(inicioDo(arquivo));
        if (tipo == null) {
            throw new BusinessRuleException("Tipo de arquivo não permitido. Envie PDF, JPG ou PNG.");
        }

        String caminho;
        try (InputStream conteudo = arquivo.getInputStream()) {
            caminho = armazenamento.salvar(conteudo, tipo);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler o arquivo enviado.", e);
        }
        try {
            AnexoManutencao anexo = AnexoManutencao.builder()
                    .manutencao(manutencao)
                    .nomeOriginal(nomeSeguro(arquivo.getOriginalFilename(), tipo))
                    .contentType(tipo.contentType())
                    .tamanhoBytes(arquivo.getSize())
                    .caminhoArmazenamento(caminho)
                    .enviadoPor(usuarioRepository.findByPublicId(CurrentUser.get().publicId()).orElse(null))
                    .build();
            return paraResposta(anexoRepository.save(anexo));
        } catch (RuntimeException e) {
            // Sem registro no banco, o arquivo ficaria órfão no disco: apaga antes de relançar.
            armazenamento.apagar(caminho);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public AnexoDownload baixar(UUID anexoId) {
        AnexoManutencao anexo = buscarAnexo(anexoId);
        acessoPolicy.exigirPodeVer(anexo.getManutencao().getEquipamento().getLaboratorio());
        return new AnexoDownload(armazenamento.abrir(anexo.getCaminhoArmazenamento()), anexo.getNomeOriginal(),
                anexo.getContentType(), anexo.getTamanhoBytes());
    }

    @Transactional
    public void remover(UUID anexoId) {
        AnexoManutencao anexo = buscarAnexo(anexoId);
        acessoPolicy.exigirPodeGerir(anexo.getManutencao().getEquipamento().getLaboratorio());
        anexoRepository.delete(anexo);
        String caminho = anexo.getCaminhoArmazenamento();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    armazenamento.apagar(caminho);
                }
            });
        } else {
            armazenamento.apagar(caminho);
        }
    }

    // ---------------------------------------------------------------------

    private static AnexoManutencaoResponseDTO paraResposta(AnexoManutencao a) {
        return new AnexoManutencaoResponseDTO(a.getPublicId(), a.getNomeOriginal(), a.getContentType(),
                a.getTamanhoBytes(), a.getEnviadoPor() == null ? null : a.getEnviadoPor().getNome(), a.getEnviadoEm());
    }

    private static byte[] inicioDo(MultipartFile arquivo) {
        try (InputStream in = arquivo.getInputStream()) {
            return in.readNBytes(TipoArquivoAnexo.BYTES_PARA_DETECTAR);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler o arquivo enviado.", e);
        }
    }

    /**
     * Nome para mostrar e para o download: sem pastas (alguns navegadores mandam o caminho inteiro),
     * sem caracteres de controle e com no máximo 255 caracteres. Sem nome, usa "anexo.<ext>".
     */
    static String nomeSeguro(String original, TipoArquivoAnexo tipo) {
        String nome = original == null ? "" : original;
        nome = nome.substring(Math.max(nome.lastIndexOf('/'), nome.lastIndexOf('\\')) + 1);
        nome = nome.replaceAll("\\p{Cntrl}", "").trim();
        if (nome.isEmpty()) {
            nome = "anexo." + tipo.extensao();
        }
        return nome.length() > 255 ? nome.substring(nome.length() - 255) : nome;
    }

    private ManutencaoEquipamento buscarManutencao(UUID id) {
        return manutencaoRepository.findByPublicIdAndEquipamentoLaboratorioUnidadePublicId(id, unidadeAtual())
                .orElseThrow(() -> new ResourceNotFoundException("Manutenção", id));
    }

    private AnexoManutencao buscarAnexo(UUID id) {
        return anexoRepository.findByPublicIdAndManutencaoEquipamentoLaboratorioUnidadePublicId(id, unidadeAtual())
                .orElseThrow(() -> new ResourceNotFoundException("Anexo", id));
    }

    private static UUID unidadeAtual() {
        if (!TenantContext.ativo()) {
            throw new BusinessRuleException("Cabeçalho X-SGL-Unidade-Id é obrigatório para esta operação.");
        }
        return TenantContext.unidadeAtual().orElseThrow();
    }
}
