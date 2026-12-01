package com.sgl.service.alertas;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sgl.model.Equipamento;
import com.sgl.model.Laboratorio;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.Notificacao;
import com.sgl.model.Usuario;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoAlertaManutencao;
import com.sgl.model.enums.TipoReferenciaNotificacao;
import com.sgl.repository.ManutencaoEquipamentoRepository;
import com.sgl.repository.NotificacaoRepository;
import com.sgl.service.PrazoManutencao;

import lombok.RequiredArgsConstructor;

/**
 * Daily maintenance alert routine (without e-mail): records each newly reached milestone once,
 * creates the bell notifications and returns, per person alerted today, what goes into their e-mail.
 */
@Service
@RequiredArgsConstructor
public class AlertaManutencaoService {

    private static final Logger LOG = LoggerFactory.getLogger(AlertaManutencaoService.class);

    private static final List<StatusManutencao> PENDENTES = List.of(StatusManutencao.AGENDADA,
            StatusManutencao.ABERTA);
    // Gestores' panel already shows the rest of the unit; their e-mail only repeats what is badly late.
    private static final int ATRASO_RELEVANTE_GESTOR = 15;

    private static final Comparator<ItemAlerta> POR_DATA = Comparator.comparing(ItemAlerta::dataPrevista)
            .thenComparing(ItemAlerta::equipamentoNome);
    // Enum declaration order is severity, ascending.
    private static final Comparator<ItemAlerta> POR_GRAVIDADE = Comparator.comparing(ItemAlerta::marco);

    private final ManutencaoEquipamentoRepository manutencaoRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final DestinatariosAlertaService destinatariosService;
    private final RegistroAlertaManutencao registro;

    /** A pending maintenance as seen today, with who is in charge of it. */
    private record Avaliacao(ItemAlerta item, SituacaoPrazo situacao, Set<Long> doResponsavel, Set<Long> gestores) {
    }

    /** Mutable state of one run. */
    private static final class Execucao {
        final Map<Long, List<Usuario>> gestoresPorUnidade = new HashMap<>();
        final List<Avaliacao> avaliacoes = new ArrayList<>();
        final Map<Long, Usuario> usuarios = new HashMap<>();
        // user id -> (maintenance id -> most severe item alerted today)
        final Map<Long, Map<UUID, ItemAlerta>> avisos = new LinkedHashMap<>();
    }

    @Transactional
    public List<ResumoDestinatario> executar(LocalDate hoje) {
        Execucao execucao = new Execucao();
        for (ManutencaoEquipamento m : manutencaoRepository.findPendentesParaAlerta(PENDENTES)) {
            try {
                avaliar(m, hoje, execucao);
            } catch (RuntimeException e) {
                // One broken maintenance must not stop the alerts of all the others.
                LOG.error("Falha ao avaliar alertas da manutenção {}", m.getPublicId(), e);
            }
        }
        notificar(execucao);
        return resumir(execucao);
    }

    private void avaliar(ManutencaoEquipamento m, LocalDate hoje, Execucao execucao) {
        Equipamento equipamento = m.getEquipamento();
        // The equipment's current lab decides who is alerted, not the lab recorded on the maintenance.
        Laboratorio lab = equipamento.getLaboratorio();
        List<Usuario> gestores = execucao.gestoresPorUnidade.computeIfAbsent(lab.getUnidade().getId(),
                destinatariosService::gestoresDaUnidade);
        DestinatariosAlerta destinatarios = destinatariosService.resolver(lab, gestores);

        int antecedencia = PrazoManutencao.antecedenciaDe(m);
        ItemAlerta item = new ItemAlerta(m.getPublicId(), equipamento.getPublicId(), equipamento.getNome(),
                lab.getNome(), m.getTipo(), m.getDataPrevista(), ChronoUnit.DAYS.between(hoje, m.getDataPrevista()),
                null);
        execucao.avaliacoes.add(new Avaliacao(item,
                PrazoManutencao.calcular(m.getStatus(), m.getDataPrevista(), antecedencia, hoje),
                ids(destinatarios.doResponsavel()), ids(destinatarios.gestores())));

        for (MarcoAlerta marco : MarcosAlertaManutencao.doDia(m.getDataPrevista(), antecedencia, hoje)) {
            if (!registrar(m, marco)) {
                continue;
            }
            List<Usuario> destinos = marco.tipo() == TipoAlertaManutencao.ESCALONAMENTO
                    ? destinatarios.gestores()
                    : destinatarios.doResponsavel();
            if (destinos.isEmpty()) {
                // Recorded anyway: otherwise the same alert would be retried (and logged) every day.
                LOG.warn("Alerta {} da manutenção {} sem destinatário (laboratório {})", marco.chave(),
                        m.getPublicId(), lab.getPublicId());
                continue;
            }
            ItemAlerta aviso = item.comMarco(marco.tipo());
            for (Usuario u : destinos) {
                execucao.usuarios.put(u.getId(), u);
                // Reached by two paths (e.g. responsável who is also gestor): keep the most severe.
                execucao.avisos.computeIfAbsent(u.getId(), id -> new LinkedHashMap<>())
                        .merge(aviso.manutencaoId(), aviso, (a, b) -> POR_GRAVIDADE.compare(a, b) >= 0 ? a : b);
            }
        }
    }

    /** False when the alert was already recorded, by an earlier run or by a concurrent one. */
    private boolean registrar(ManutencaoEquipamento m, MarcoAlerta marco) {
        try {
            return registro.registrar(m, marco);
        } catch (DataIntegrityViolationException e) {
            LOG.info("Alerta {} da manutenção {} já registrado por outra execução", marco.chave(), m.getPublicId());
            return false;
        }
    }

    private void notificar(Execucao execucao) {
        List<Notificacao> notificacoes = new ArrayList<>();
        execucao.avisos.forEach((usuarioId, itens) -> itens.values().forEach(item -> notificacoes.add(
                Notificacao.builder().destinatario(execucao.usuarios.get(usuarioId))
                        .titulo(TextoAlertaManutencao.titulo(item))
                        .mensagem(TextoAlertaManutencao.mensagem(item))
                        .referenciaTipo(TipoReferenciaNotificacao.EQUIPAMENTO)
                        .referenciaId(item.equipamentoId()).build())));
        notificacaoRepository.saveAll(notificacoes);
    }

    private List<ResumoDestinatario> resumir(Execucao execucao) {
        List<ResumoDestinatario> resumos = new ArrayList<>();
        execucao.avisos.forEach((usuarioId, itens) -> {
            Usuario u = execucao.usuarios.get(usuarioId);
            List<ItemAlerta> avisosDeHoje = itens.values().stream().sorted(POR_DATA).toList();
            resumos.add(new ResumoDestinatario(u.getPublicId(), u.getNome(), u.getEmail(), avisosDeHoje,
                    aindaPendentes(usuarioId, itens.keySet(), execucao.avaliacoes)));
        });
        resumos.sort(Comparator.comparing(ResumoDestinatario::nome, Comparator.nullsLast(Comparator.naturalOrder())));
        return resumos;
    }

    /**
     * Spec §6. As responsável (or as gestor covering a lab without one): every other late or
     * upcoming maintenance of those labs. As gestor of the unit: only those late 15+ days.
     */
    private List<ItemAlerta> aindaPendentes(Long usuarioId, Set<UUID> avisadasHoje, List<Avaliacao> avaliacoes) {
        return avaliacoes.stream()
                .filter(a -> !avisadasHoje.contains(a.item().manutencaoId()))
                .filter(a -> a.situacao() == SituacaoPrazo.ATRASADA || a.situacao() == SituacaoPrazo.PROXIMA)
                .filter(a -> a.doResponsavel().contains(usuarioId)
                        || (a.gestores().contains(usuarioId) && -a.item().dias() >= ATRASO_RELEVANTE_GESTOR))
                .map(Avaliacao::item)
                .sorted(POR_DATA)
                .toList();
    }

    private static Set<Long> ids(List<Usuario> usuarios) {
        return usuarios.stream().map(Usuario::getId).collect(Collectors.toSet());
    }
}
