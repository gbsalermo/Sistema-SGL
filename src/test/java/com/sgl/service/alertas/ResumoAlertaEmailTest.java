package com.sgl.service.alertas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.sgl.model.enums.TipoManutencao;
import com.sgl.service.email.MensagemEmail;
import org.junit.jupiter.api.Test;

class ResumoAlertaEmailTest {

    private final ResumoAlertaEmail montador = new ResumoAlertaEmail();

    private static ItemAlerta item(String equipamento, TipoManutencao tipo, LocalDate data, long dias) {
        return new ItemAlerta(UUID.randomUUID(), UUID.randomUUID(), equipamento, "Lab. Solos", tipo, data, dias,
                null);
    }

    private static ResumoDestinatario resumo(List<ItemAlerta> avisos, List<ItemAlerta> pendentes) {
        return new ResumoDestinatario(UUID.randomUUID(), "Maria", "maria@embrapa.br", avisos, pendentes);
    }

    @Test
    void assuntoSingularEPlural() {
        ItemAlerta a = item("Autoclave", TipoManutencao.CALIBRACAO, LocalDate.of(2026, 11, 16), -15);
        ItemAlerta b = item("Estufa", TipoManutencao.PREVENTIVA, LocalDate.of(2026, 12, 8), 7);

        assertThat(montador.montar(resumo(List.of(a), List.of()), "https://x").assunto())
                .isEqualTo("1 manutenção precisa de atenção");
        assertThat(montador.montar(resumo(List.of(a, b), List.of()), "https://x").assunto())
                .isEqualTo("2 manutenções precisam de atenção");
    }

    @Test
    void listaAvisosEPendentes() {
        ItemAlerta a = item("Autoclave", TipoManutencao.CALIBRACAO, LocalDate.of(2026, 11, 16), -15);
        ItemAlerta b = item("Estufa", TipoManutencao.PREVENTIVA, LocalDate.of(2026, 12, 8), 7);
        ItemAlerta p = item("Balança", TipoManutencao.PREVENTIVA, LocalDate.of(2026, 12, 23), 22);

        MensagemEmail email = montador.montar(resumo(List.of(a, b), List.of(p)), "https://sgl.exemplo");

        assertThat(email.para()).isEqualTo("maria@embrapa.br");
        assertThat(email.texto())
                .contains("Avisos de hoje")
                .contains("• Autoclave (Lab. Solos) — Calibração ATRASADA há 15 dias (prevista 16/11)")
                .contains("• Estufa (Lab. Solos) — Preventiva vence em 7 dias (prevista 08/12)")
                .contains("Ainda pendentes")
                .contains("• Balança (Lab. Solos) — Preventiva vence em 22 dias (prevista 23/12)")
                .contains("https://sgl.exemplo");
        assertThat(email.html()).contains("Ainda pendentes").contains("Abrir o SGL")
                .contains("href=\"https://sgl.exemplo\"");
    }

    @Test
    void semPendentesOmiteASecao() {
        ItemAlerta a = item("Autoclave", TipoManutencao.CALIBRACAO, LocalDate.of(2026, 11, 16), -15);

        MensagemEmail email = montador.montar(resumo(List.of(a), List.of()), "https://x");

        assertThat(email.html()).doesNotContain("Ainda pendentes");
        assertThat(email.texto()).doesNotContain("Ainda pendentes");
    }

    @Test
    void nomesComHtmlSaoEscapados() {
        ItemAlerta a = item("Estufa <b>&", TipoManutencao.PREVENTIVA, LocalDate.of(2026, 12, 8), 7);

        MensagemEmail email = montador.montar(resumo(List.of(a), List.of()), "https://x");

        assertThat(email.html()).contains("Estufa &lt;b&gt;&amp;").doesNotContain("<b>");
    }

    @Test
    void escapaONomeEAUrlBase() {
        ItemAlerta a = item("Autoclave", TipoManutencao.CALIBRACAO, LocalDate.of(2026, 11, 16), -15);
        ResumoDestinatario r = new ResumoDestinatario(UUID.randomUUID(), "<script>alert(1)</script> & Cia",
                "maria@embrapa.br", List.of(a), List.of());

        MensagemEmail email = montador.montar(r, "https://x\"><img src=y>");

        assertThat(email.html())
                .doesNotContain("<script>")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; Cia")
                .doesNotContain("<img src=y>")
                .contains("href=\"https://x&quot;&gt;&lt;img src=y&gt;\"");
    }
}
