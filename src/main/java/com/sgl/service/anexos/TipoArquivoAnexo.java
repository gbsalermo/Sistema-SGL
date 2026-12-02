package com.sgl.service.anexos;

/**
 * Tipos de arquivo aceitos como anexo. O tipo é descoberto pelos primeiros bytes do arquivo
 * ("assinatura"), e não pela extensão ou pelo Content-Type enviados pelo navegador, que podem mentir:
 * um executável renomeado para ".pdf" continua sendo recusado.
 */
public enum TipoArquivoAnexo {

    PDF("pdf", "application/pdf", new byte[] {0x25, 0x50, 0x44, 0x46}),                 // "%PDF"
    JPEG("jpg", "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    PNG("png", "image/png", new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});

    /** Quantos bytes do começo do arquivo bastam para reconhecer qualquer tipo aceito. */
    public static final int BYTES_PARA_DETECTAR = 8;

    private final String extensao;
    private final String contentType;
    private final byte[] assinatura;

    TipoArquivoAnexo(String extensao, String contentType, byte[] assinatura) {
        this.extensao = extensao;
        this.contentType = contentType;
        this.assinatura = assinatura;
    }

    public String extensao() {
        return extensao;
    }

    public String contentType() {
        return contentType;
    }

    /** Reconhece o tipo pelo começo do arquivo; null quando não é PDF, JPEG nem PNG. */
    public static TipoArquivoAnexo detectar(byte[] inicio) {
        if (inicio == null) {
            return null;
        }
        for (TipoArquivoAnexo tipo : values()) {
            if (inicio.length >= tipo.assinatura.length && comecaCom(inicio, tipo.assinatura)) {
                return tipo;
            }
        }
        return null;
    }

    private static boolean comecaCom(byte[] dados, byte[] prefixo) {
        for (int i = 0; i < prefixo.length; i++) {
            if (dados[i] != prefixo[i]) {
                return false;
            }
        }
        return true;
    }
}
