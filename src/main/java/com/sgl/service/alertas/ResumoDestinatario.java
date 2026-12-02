package com.sgl.service.alertas;

import java.util.List;
import java.util.UUID;

/** What one person was alerted about today, plus what is still pending for them (for the e-mail). */
public record ResumoDestinatario(UUID usuarioId, String nome, String email, List<ItemAlerta> avisosDeHoje,
        List<ItemAlerta> aindaPendentes) {
}
