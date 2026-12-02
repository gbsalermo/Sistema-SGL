package com.sgl.service.anexos;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import com.sgl.exception.ResourceNotFoundException;

/**
 * Grava, abre e apaga os arquivos dos anexos numa pasta do servidor ({@code sgl.anexos.diretorio};
 * em produção, um volume Docker incluído no backup).
 *
 * <p>Segurança: o nome no disco é sempre gerado aqui ({@code aaaa/mm/<uuid>.<ext>}). Mesmo assim,
 * todo caminho recebido é normalizado e conferido para não sair da pasta raiz (defesa contra
 * "../" vindo de um registro adulterado).
 */
@Component
public class ArmazenamentoAnexos {

    private final Path raiz;

    public ArmazenamentoAnexos(@Value("${sgl.anexos.diretorio}") String diretorio) {
        this.raiz = Paths.get(diretorio).toAbsolutePath().normalize();
    }

    /** Copia o conteúdo para um arquivo novo e devolve o caminho relativo gravado no banco. */
    public String salvar(InputStream conteudo, TipoArquivoAnexo tipo) {
        LocalDate hoje = LocalDate.now();
        String relativo = String.format("%04d/%02d/%s.%s", hoje.getYear(), hoje.getMonthValue(),
                UUID.randomUUID(), tipo.extensao());
        Path destino = resolver(relativo);
        try {
            Files.createDirectories(destino.getParent());
            Files.copy(conteudo, destino);
            return relativo;
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar o anexo.", e);
        }
    }

    /** Abre o arquivo para download; 404 se ele não estiver mais no disco. */
    public Resource abrir(String caminho) {
        Path arquivo = resolver(caminho);
        if (!Files.isRegularFile(arquivo)) {
            throw new ResourceNotFoundException("Arquivo do anexo não encontrado.");
        }
        return new PathResource(arquivo);
    }

    /** Apaga o arquivo; não faz nada se ele já não existe. */
    public void apagar(String caminho) {
        try {
            Files.deleteIfExists(resolver(caminho));
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível apagar o anexo.", e);
        }
    }

    private Path resolver(String caminho) {
        Path arquivo = raiz.resolve(caminho).normalize();
        if (!arquivo.startsWith(raiz) || Paths.get(caminho).isAbsolute()) {
            throw new IllegalArgumentException("Caminho de anexo inválido.");
        }
        return arquivo;
    }
}
