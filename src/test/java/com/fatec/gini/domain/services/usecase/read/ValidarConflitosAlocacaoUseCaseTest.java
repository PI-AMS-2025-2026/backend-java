package com.fatec.gini.domain.services.usecase.read;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.domain.entities.BlocoHorario;
import com.fatec.gini.domain.entities.DiaSemana;
import com.fatec.gini.domain.entities.Disciplina;
import com.fatec.gini.domain.entities.PeriodoAtividadeQuadro;
import com.fatec.gini.domain.entities.Professor;
import com.fatec.gini.domain.entities.QuadroHorario;
import com.fatec.gini.domain.entities.Sala;
import com.fatec.gini.domain.entities.Turma;
import com.fatec.gini.infrastructure.repositories.AlocacaoRepository;
import com.fatec.gini.infrastructure.repositories.DisponibilidadeProfessorRepository;
import com.fatec.gini.web.exception.BusinessException;

@ExtendWith(MockitoExtension.class)
class ValidarConflitosAlocacaoUseCaseTest {

    private static final LocalTime INICIO = LocalTime.of(7, 50);
    private static final LocalTime FIM = LocalTime.of(8, 35);
    // Período do quadro em validação: as consultas recebem estas datas.
    private static final LocalDate PERIODO_INICIO = LocalDate.of(2026, 2, 1);
    private static final LocalDate PERIODO_FIM = LocalDate.of(2026, 6, 30);

    @Mock
    private AlocacaoRepository repository;

    @Mock
    private DisponibilidadeProfessorRepository disponibilidades;

    private Alocacao alocacao;

    @BeforeEach
    void setUp() {
        Turma turma = new Turma();
        turma.setId(1L);
        Disciplina disciplina = new Disciplina();
        disciplina.setId(2L);
        Sala sala = new Sala();
        sala.setId(3L);
        Professor professor = new Professor();
        professor.setId(6L);
        // Bloco de 45 min que se sobrepõe ao de 50 min 07:40-08:30.
        BlocoHorario bloco = new BlocoHorario(INICIO, FIM, 45);
        bloco.setId(4L);
        PeriodoAtividadeQuadro periodo = new PeriodoAtividadeQuadro();
        periodo.setDataInicio(PERIODO_INICIO);
        periodo.setDataFim(PERIODO_FIM);
        QuadroHorario quadro = new QuadroHorario();
        quadro.setId(7L);
        quadro.setPeriodoAtividadeQuadro(periodo);
        alocacao = new Alocacao(turma, disciplina, sala, professor, DiaSemana.SEGUNDA, bloco, quadro);
    }

    @Test
    void deveAceitarSalaLivre() {
        when(repository.existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, null, PERIODO_INICIO, PERIODO_FIM))
                .thenReturn(false);

        assertThatCode(() -> new ValidarConflitoSalaBlocoHorarioUseCase(repository).executar(alocacao))
                .doesNotThrowAnyException();
        verify(repository).existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, null, PERIODO_INICIO, PERIODO_FIM);
    }

    @Test
    void deveRejeitarSalaOcupadaPorHorarioSobreposto() {
        when(repository.existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, null, PERIODO_INICIO, PERIODO_FIM))
                .thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarConflitoSalaBlocoHorarioUseCase(repository).executar(alocacao));
    }

    @Test
    void deveIgnorarPropriaAlocacaoNaConsultaDeSalaAoEditar() {
        alocacao.setId(10L);
        when(repository.existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, 10L, PERIODO_INICIO, PERIODO_FIM))
                .thenReturn(false);

        assertThatCode(() -> new ValidarConflitoSalaBlocoHorarioUseCase(repository).executar(alocacao))
                .doesNotThrowAnyException();
        verify(repository).existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, 10L, PERIODO_INICIO, PERIODO_FIM);
    }

    @Test
    void deveRejeitarConflitoDeTurma() {
        when(repository.existsConflitoTurmaHorario(1L, DiaSemana.SEGUNDA, INICIO, FIM, null, PERIODO_INICIO, PERIODO_FIM)).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarConflitoTurmaBlocoHorarioUseCase(repository).executar(alocacao));
    }

    @Test
    void deveAceitarTurmaSemConflito() {
        when(repository.existsConflitoTurmaHorario(1L, DiaSemana.SEGUNDA, INICIO, FIM, null, PERIODO_INICIO, PERIODO_FIM)).thenReturn(false);

        assertThatCode(() -> new ValidarConflitoTurmaBlocoHorarioUseCase(repository).executar(alocacao))
                .doesNotThrowAnyException();
    }

    @Test
    void deveRejeitarProfessorJaAlocadoEmHorarioSobreposto() {
        when(disponibilidades.verificarDisponibilidadeProfessor(6L, DiaSemana.SEGUNDA, 4L)).thenReturn(true);
        when(repository.existsConflitoProfessorHorario(6L, DiaSemana.SEGUNDA, INICIO, FIM, null, PERIODO_INICIO, PERIODO_FIM)).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarDisponibilidadeProfessorUseCase(repository, disponibilidades).executar(alocacao));
    }

    @Test
    void deveAceitarProfessorDisponivelESemSobreposicao() {
        when(disponibilidades.verificarDisponibilidadeProfessor(6L, DiaSemana.SEGUNDA, 4L)).thenReturn(true);
        when(repository.existsConflitoProfessorHorario(6L, DiaSemana.SEGUNDA, INICIO, FIM, null, PERIODO_INICIO, PERIODO_FIM)).thenReturn(false);

        assertThatCode(() -> new ValidarDisponibilidadeProfessorUseCase(repository, disponibilidades)
                .executar(alocacao)).doesNotThrowAnyException();
    }

    @Test
    void deveRejeitarDuplicidadeNaCriacao() {
        when(repository.existsByQuadroHorarioIdAndTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioId(
                7L, 1L, 2L, 3L, DiaSemana.SEGUNDA, 4L)).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarDuplicidadeAlocacaoUseCase(repository).executarCriacao(alocacao));
    }

    @Test
    void deveIgnorarPropriaAlocacaoNaAtualizacaoQuandoNaoHouverOutraDuplicada() {
        alocacao.setId(10L);
        when(repository.existsByQuadroHorarioIdAndTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioIdAndIdNot(
                7L, 1L, 2L, 3L, DiaSemana.SEGUNDA, 4L, 10L)).thenReturn(false);

        assertThatCode(() -> new ValidarDuplicidadeAlocacaoUseCase(repository).executarAtualizacao(alocacao))
                .doesNotThrowAnyException();
    }
}
