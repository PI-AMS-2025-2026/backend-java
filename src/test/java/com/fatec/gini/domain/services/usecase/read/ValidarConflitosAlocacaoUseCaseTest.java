package com.fatec.gini.domain.services.usecase.read;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.fatec.gini.domain.entities.Professor;
import com.fatec.gini.domain.entities.Sala;
import com.fatec.gini.domain.entities.Turma;
import com.fatec.gini.infrastructure.repositories.AlocacaoRepository;
import com.fatec.gini.infrastructure.repositories.DisponibilidadeProfessorRepository;
import com.fatec.gini.web.exception.BusinessException;

@ExtendWith(MockitoExtension.class)
class ValidarConflitosAlocacaoUseCaseTest {

    private static final LocalTime INICIO = LocalTime.of(7, 50);
    private static final LocalTime FIM = LocalTime.of(8, 35);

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
        alocacao = new Alocacao(turma, disciplina, sala, professor, DiaSemana.SEGUNDA, bloco, null);
    }

    @Test
    void deveAceitarSalaLivre() {
        when(repository.existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, null))
                .thenReturn(false);

        assertThatCode(() -> new ValidarConflitoSalaBlocoHorarioUseCase(repository).executar(alocacao))
                .doesNotThrowAnyException();
        verify(repository).existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, null);
    }

    @Test
    void deveRejeitarSalaOcupadaPorHorarioSobreposto() {
        when(repository.existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, null))
                .thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarConflitoSalaBlocoHorarioUseCase(repository).executar(alocacao));
    }

    @Test
    void deveIgnorarPropriaAlocacaoNaConsultaDeSalaAoEditar() {
        alocacao.setId(10L);
        when(repository.existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, 10L))
                .thenReturn(false);

        assertThatCode(() -> new ValidarConflitoSalaBlocoHorarioUseCase(repository).executar(alocacao))
                .doesNotThrowAnyException();
        verify(repository).existsConflitoSalaHorario(3L, DiaSemana.SEGUNDA, INICIO, FIM, 10L);
    }

    @Test
    void deveRejeitarConflitoDeTurma() {
        when(repository.existsConflitoTurmaHorario(1L, DiaSemana.SEGUNDA, INICIO, FIM, null)).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarConflitoTurmaBlocoHorarioUseCase(repository).executar(alocacao));
    }

    @Test
    void deveAceitarTurmaSemConflito() {
        when(repository.existsConflitoTurmaHorario(1L, DiaSemana.SEGUNDA, INICIO, FIM, null)).thenReturn(false);

        assertThatCode(() -> new ValidarConflitoTurmaBlocoHorarioUseCase(repository).executar(alocacao))
                .doesNotThrowAnyException();
    }

    @Test
    void deveRejeitarProfessorJaAlocadoEmHorarioSobreposto() {
        when(disponibilidades.verificarDisponibilidadeProfessor(6L, DiaSemana.SEGUNDA, 4L)).thenReturn(true);
        when(repository.existsConflitoProfessorHorario(6L, DiaSemana.SEGUNDA, INICIO, FIM, null)).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarDisponibilidadeProfessorUseCase(repository, disponibilidades).executar(alocacao));
    }

    @Test
    void deveAceitarProfessorDisponivelESemSobreposicao() {
        when(disponibilidades.verificarDisponibilidadeProfessor(6L, DiaSemana.SEGUNDA, 4L)).thenReturn(true);
        when(repository.existsConflitoProfessorHorario(6L, DiaSemana.SEGUNDA, INICIO, FIM, null)).thenReturn(false);

        assertThatCode(() -> new ValidarDisponibilidadeProfessorUseCase(repository, disponibilidades)
                .executar(alocacao)).doesNotThrowAnyException();
    }

    @Test
    void deveRejeitarDuplicidadeNaCriacao() {
        when(repository.existsByTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioId(
                1L, 2L, 3L, DiaSemana.SEGUNDA, 4L)).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> new ValidarDuplicidadeAlocacaoUseCase(repository).executarCriacao(alocacao));
    }

    @Test
    void deveIgnorarPropriaAlocacaoNaAtualizacaoQuandoNaoHouverOutraDuplicada() {
        alocacao.setId(10L);
        when(repository.existsByTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioIdAndIdNot(
                1L, 2L, 3L, DiaSemana.SEGUNDA, 4L, 10L)).thenReturn(false);

        assertThatCode(() -> new ValidarDuplicidadeAlocacaoUseCase(repository).executarAtualizacao(alocacao))
                .doesNotThrowAnyException();
    }
}
