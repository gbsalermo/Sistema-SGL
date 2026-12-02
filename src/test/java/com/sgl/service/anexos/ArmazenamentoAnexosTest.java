package com.sgl.service.anexos;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sgl.exception.ResourceNotFoundException;

/** Testes do armazenamento em disco dos anexos, numa pasta temporária. */
class ArmazenamentoAnexosTest {

    static final byte[] PDF = "%PDF-1.7 conteudo".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path raiz;

    private ArmazenamentoAnexos armazenamento;

    @BeforeEach
    void setUp() {
        armazenamento = new ArmazenamentoAnexos(raiz.toString());
    }

    @Test
    void salvaEmPastaDoMesComNomeGerado() {
        String caminho = armazenamento.salvar(new ByteArrayInputStream(PDF), TipoArquivoAnexo.PDF);

        assertTrue(caminho.matches("\\d{4}/\\d{2}/[0-9a-f-]{36}\\.pdf"), caminho);
        assertTrue(Files.exists(raiz.resolve(caminho)));
    }

    @Test
    void abrirDevolveOMesmoConteudo() throws Exception {
        String caminho = armazenamento.salvar(new ByteArrayInputStream(PDF), TipoArquivoAnexo.PDF);

        assertArrayEquals(PDF, armazenamento.abrir(caminho).getInputStream().readAllBytes());
    }

    @Test
    void apagarRemoveEOSilenciosoSeNaoExiste() {
        String caminho = armazenamento.salvar(new ByteArrayInputStream(PDF), TipoArquivoAnexo.PDF);

        armazenamento.apagar(caminho);
        armazenamento.apagar(caminho); // segunda vez: não pode lançar

        assertFalse(Files.exists(raiz.resolve(caminho)));
    }

    @Test
    void abrirArquivoInexistenteDa404() {
        ResourceNotFoundException erro = assertThrows(ResourceNotFoundException.class,
                () -> armazenamento.abrir("2026/12/nao-existe.pdf"));
        assertEquals("Arquivo do anexo não encontrado.", erro.getMessage());
    }

    @Test
    void caminhoForaDaRaizEhRecusado() {
        assertThrows(IllegalArgumentException.class, () -> armazenamento.abrir("../fora.pdf"));
        assertThrows(IllegalArgumentException.class, () -> armazenamento.apagar("/etc/passwd"));
    }

    @Test
    void detectaTipoPeloConteudo() {
        assertEquals(TipoArquivoAnexo.PDF, TipoArquivoAnexo.detectar(PDF));
        assertEquals(TipoArquivoAnexo.JPEG, TipoArquivoAnexo.detectar(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00}));
        assertEquals(TipoArquivoAnexo.PNG, TipoArquivoAnexo.detectar(
                new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}));
        assertNull(TipoArquivoAnexo.detectar("MZ executavel".getBytes(StandardCharsets.US_ASCII)));
        assertNull(TipoArquivoAnexo.detectar(new byte[] {0x50, 0x4B, 0x03, 0x04})); // ZIP
        assertNull(TipoArquivoAnexo.detectar(new byte[] {0x25})); // curto demais
    }
}
