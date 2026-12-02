package com.sgl.service;

import java.time.LocalDate;
import java.util.UUID;

import com.sgl.model.Equipamento;
import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.PlanoManutencaoEquipamento;
import com.sgl.model.Usuario;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

/**
 * Monta (sem gravar) uma manutenção AGENDADA. Compartilhado entre o serviço de planos
 * e o de manutenções, para a "fotografia" do laboratório e os valores iniciais ficarem
 * num lugar só.
 */
final class AgendamentoManutencao {

    private AgendamentoManutencao() {
    }

    /** Agendada de um plano: tipo vem do plano. */
    static ManutencaoEquipamento doPlano(PlanoManutencaoEquipamento plano, LocalDate dataPrevista, Usuario usuario) {
        ManutencaoEquipamento m = nova(plano.getEquipamento(), plano.getTipo(), dataPrevista, usuario);
        m.setPlano(plano);
        return m;
    }

    /** Agendada avulsa (sem plano). */
    static ManutencaoEquipamento avulsa(Equipamento equipamento, TipoManutencao tipo, LocalDate dataPrevista,
            Usuario usuario) {
        return nova(equipamento, tipo, dataPrevista, usuario);
    }

    private static ManutencaoEquipamento nova(Equipamento equipamento, TipoManutencao tipo, LocalDate dataPrevista,
            Usuario usuario) {
        ManutencaoEquipamento m = new ManutencaoEquipamento();
        m.setPublicId(UUID.randomUUID());
        m.setEquipamento(equipamento);
        // Fotografia: o laboratório de hoje, para o histórico não mudar se o equipamento mudar de lab.
        m.setLaboratorio(equipamento.getLaboratorio());
        m.setTipo(tipo);
        m.setStatus(StatusManutencao.AGENDADA);
        m.setDataPrevista(dataPrevista);
        m.setEquipamentoParado(false);
        m.setRegistradoPor(usuario);
        return m;
    }
}
