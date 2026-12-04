package com.fatec.gini.domain.services.usecase.read;

import java.time.LocalDate;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.domain.entities.PeriodoAtividadeQuadro;
import com.fatec.gini.domain.entities.QuadroHorario;

/**
 * Datas do período de atividade do quadro em validação.
 *
 * <p>
 * As regras de conflito e de carga do professor só consideram alocações de
 * quadros ATIVOS cujo período se sobrepõe a este intervalo. Sem quadro ou sem
 * período, as datas ficam nulas e nenhuma alocação é descartada por data
 * (continuam valendo só as de quadros ATIVOS); nas consultas, as datas nulas
 * viram os limites {@link #inicioConsulta()} e {@link #fimConsulta()}.
 * </p>
 */
public record PeriodoReferencia(LocalDate inicio, LocalDate fim) {

    public static final PeriodoReferencia SEM_FILTRO = new PeriodoReferencia(null, null);

    public static PeriodoReferencia de(Alocacao alocacao) {
        return alocacao == null ? SEM_FILTRO : de(alocacao.getQuadroHorario());
    }

    public static PeriodoReferencia de(QuadroHorario quadro) {
        if (quadro == null) {
            return SEM_FILTRO;
        }
        PeriodoAtividadeQuadro periodo = quadro.getPeriodoAtividadeQuadro();
        return periodo == null ? SEM_FILTRO : new PeriodoReferencia(periodo.getDataInicio(), periodo.getDataFim());
    }

    // Limites usados nas consultas quando a data é desconhecida. As consultas
    // nunca recebem data nula: no PostgreSQL, "? IS NULL" com uma data nula
    // falha com "could not determine data type of parameter".
    private static final LocalDate MINIMO = LocalDate.of(1, 1, 1);
    private static final LocalDate MAXIMO = LocalDate.of(9999, 12, 31);

    /** Início para as consultas: sem data, o menor valor (não filtra). */
    public LocalDate inicioConsulta() {
        return inicio == null ? MINIMO : inicio;
    }

    /** Fim para as consultas: sem data, o maior valor (não filtra). */
    public LocalDate fimConsulta() {
        return fim == null ? MAXIMO : fim;
    }

    /** true quando as duas datas são conhecidas. */
    public boolean completo() {
        return inicio != null && fim != null;
    }

    /** Intervalos fechados [inicio, fim]; datas nulas contam como sobrepostas. */
    public boolean sobrepoe(PeriodoReferencia outro) {
        return (fim == null || outro.inicio() == null || !outro.inicio().isAfter(fim))
                && (inicio == null || outro.fim() == null || !outro.fim().isBefore(inicio));
    }
}
