package com.sgl.dto.response;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.sgl.model.ManutencaoEquipamento;
import com.sgl.model.enums.ExecutorManutencao;
import com.sgl.model.enums.SituacaoPrazo;
import com.sgl.service.PrazoManutencao;
import com.sgl.model.enums.StatusManutencao;
import com.sgl.model.enums.TipoManutencao;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

@Schema(description = "Manutenção de equipamento retornada pela API.")
@Data
@NoArgsConstructor
public class ManutencaoEquipamentoResponseDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID id;
    private UUID equipamentoId;
    private UUID laboratorioId;
    private TipoManutencao tipo;
    private StatusManutencao status;
    private LocalDate dataPrevista;
    private LocalDate dataAbertura;
    private LocalDate dataConclusao;
    private boolean equipamentoParado;
    private String descricaoProblema;
    private String servicoRealizado;
    private ExecutorManutencao executorTipo;
    private String empresaExecutora;
    private String tecnico;
    private String numeroOsNf;
    private BigDecimal custo;
    private String motivoCancelamento;
    private String registradoPorNome;
    private LocalDateTime criadoEm;
    private LocalDateTime atualizadoEm;

    @Schema(description = "Dias em que o equipamento ficou parado; só existe quando parou e a manutenção já foi concluída.")
    private Long diasParado;

    @Schema(description = "Plano de manutenção que originou esta manutenção; nulo quando é avulsa.")
    private UUID planoId;

    @Schema(description = "Situação do prazo (NO_PRAZO, PROXIMA ou ATRASADA); nula quando não está agendada/aberta.")
    private SituacaoPrazo situacaoPrazo;

    /** Converte a entidade e já calcula o prazo em relação a {@code hoje}. */
    public ManutencaoEquipamentoResponseDTO(ManutencaoEquipamento m, LocalDate hoje) {
        this(m);
        this.situacaoPrazo = PrazoManutencao.calcular(
                m.getStatus(), m.getDataPrevista(), PrazoManutencao.antecedenciaDe(m), hoje);
    }

    /** Converte a entidade; só expõe publicIds, nunca o id numérico. */
    public ManutencaoEquipamentoResponseDTO(ManutencaoEquipamento m) {
        this.id = m.getPublicId();
        this.equipamentoId = m.getEquipamento().getPublicId();
        this.laboratorioId = m.getLaboratorio().getPublicId();
        this.tipo = m.getTipo();
        this.status = m.getStatus();
        this.dataPrevista = m.getDataPrevista();
        this.dataAbertura = m.getDataAbertura();
        this.dataConclusao = m.getDataConclusao();
        this.equipamentoParado = m.isEquipamentoParado();
        this.descricaoProblema = m.getDescricaoProblema();
        this.servicoRealizado = m.getServicoRealizado();
        this.executorTipo = m.getExecutorTipo();
        this.empresaExecutora = m.getEmpresaExecutora();
        this.tecnico = m.getTecnico();
        this.numeroOsNf = m.getNumeroOsNf();
        this.custo = m.getCusto();
        this.motivoCancelamento = m.getMotivoCancelamento();
        this.registradoPorNome = m.getRegistradoPor() != null ? m.getRegistradoPor().getNome() : null;
        this.planoId = m.getPlano() != null ? m.getPlano().getPublicId() : null;
        this.criadoEm = m.getCriadoEm();
        this.atualizadoEm = m.getAtualizadoEm();
        if (m.isEquipamentoParado() && m.getStatus() == StatusManutencao.CONCLUIDA
                && m.getDataAbertura() != null && m.getDataConclusao() != null) {
            this.diasParado = ChronoUnit.DAYS.between(m.getDataAbertura(), m.getDataConclusao());
        }
    }
}
