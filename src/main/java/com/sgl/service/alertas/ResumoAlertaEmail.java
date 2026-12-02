package com.sgl.service.alertas;

import java.time.format.DateTimeFormatter;
import java.util.List;

import com.sgl.service.email.MensagemEmail;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Builds the daily maintenance summary e-mail of one recipient. */
@Component
public class ResumoAlertaEmail {

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    public MensagemEmail montar(ResumoDestinatario resumo, String baseUrl) {
        int total = resumo.avisosDeHoje().size();
        String assunto = total == 1 ? "1 manutenção precisa de atenção"
                : total + " manutenções precisam de atenção";

        StringBuilder html = new StringBuilder();
        StringBuilder texto = new StringBuilder();
        html.append("<p>Olá, ").append(escapar(resumo.nome())).append(".</p>");
        texto.append("Olá, ").append(resumo.nome()).append(".\n");

        secao(html, texto, "Avisos de hoje", resumo.avisosDeHoje());
        if (!resumo.aindaPendentes().isEmpty()) {
            secao(html, texto, "Ainda pendentes", resumo.aindaPendentes());
        }

        html.append("<p><a href=\"").append(escapar(baseUrl)).append("\" style=\"display:inline-block;")
                .append("background-color:#2e7d32;color:#ffffff;text-decoration:none;padding:12px 24px;")
                .append("border-radius:4px;font-weight:bold;\">Abrir o SGL</a></p>");
        texto.append("\nAbrir o SGL: ").append(baseUrl);

        return new MensagemEmail(resumo.email(), assunto, html.toString(), texto.toString());
    }

    private static void secao(StringBuilder html, StringBuilder texto, String titulo, List<ItemAlerta> itens) {
        html.append("<h3>").append(titulo).append("</h3><ul>");
        texto.append('\n').append(titulo).append('\n');
        for (ItemAlerta item : itens) {
            String linha = linha(item);
            html.append("<li>").append(escapar(linha)).append("</li>");
            texto.append("• ").append(linha).append('\n');
        }
        html.append("</ul>");
    }

    /** E.g. "Autoclave (Lab. Solos) — Calibração atrasada há 15 dias (prevista 16/11)". */
    private static String linha(ItemAlerta item) {
        String descricao = TextoAlertaManutencao.titulo(item);
        // Spec §6 shows overdue items with the word in capitals to stand out in a plain-text list.
        if (item.dias() < 0) {
            descricao = descricao.replace(" atrasada ", " ATRASADA ");
        }
        return item.equipamentoNome() + " (" + item.laboratorioNome() + ") — " + descricao + " (prevista "
                + DIA_MES.format(item.dataPrevista()) + ")";
    }

    private static String escapar(String valor) {
        return HtmlUtils.htmlEscape(valor == null ? "" : valor);
    }
}
