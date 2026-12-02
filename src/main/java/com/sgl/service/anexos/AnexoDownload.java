package com.sgl.service.anexos;

import org.springframework.core.io.Resource;

/** O que o controller precisa para devolver o arquivo de um anexo. */
public record AnexoDownload(Resource conteudo, String nomeOriginal, String contentType, long tamanhoBytes) {
}
