package com.fatec.gini.infrastructure.repositories;

import java.time.LocalTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.domain.entities.DiaSemana;

public interface AlocacaoRepository extends JpaRepository<Alocacao, Long> {


    /*
     * REGRAS DE CONFLITO (sala, professor e turma).
     *
     * O conflito é pela SOBREPOSIÇÃO REAL de horário no mesmo dia, e não pelo
     * id do bloco: há blocos de 45 e de 50 minutos que se sobrepõem (ex.:
     * 07:40-08:30 e 07:50-08:35). Dois intervalos [inicio, fim) se sobrepõem
     * quando cada um começa antes de o outro terminar; blocos apenas
     * encostados (um termina às 08:30 e o outro começa às 08:30) não conflitam.
     *
     * alocacaoId é opcional: na edição, ignora a própria alocação.
     */
    @Query("""
            SELECT COUNT(a) > 0
            FROM Alocacao a
            WHERE a.sala.id = :salaId
              AND a.diaSemana = :diaSemana
              AND a.blocoHorario.horaInicio < :horaFim
              AND a.blocoHorario.horaFim > :horaInicio
              AND (:alocacaoId IS NULL OR a.id <> :alocacaoId)
            """)
    boolean existsConflitoSalaHorario(
            @Param("salaId") Long salaId,
            @Param("diaSemana") DiaSemana diaSemana,
            @Param("horaInicio") LocalTime horaInicio,
            @Param("horaFim") LocalTime horaFim,
            @Param("alocacaoId") Long alocacaoId);

    @Query("""
            SELECT COUNT(a) > 0
            FROM Alocacao a
            WHERE a.professor.id = :professorId
              AND a.diaSemana = :diaSemana
              AND a.blocoHorario.horaInicio < :horaFim
              AND a.blocoHorario.horaFim > :horaInicio
              AND (:alocacaoId IS NULL OR a.id <> :alocacaoId)
            """)
    boolean existsConflitoProfessorHorario(
            @Param("professorId") Long professorId,
            @Param("diaSemana") DiaSemana diaSemana,
            @Param("horaInicio") LocalTime horaInicio,
            @Param("horaFim") LocalTime horaFim,
            @Param("alocacaoId") Long alocacaoId);

    @Query("""
            SELECT COUNT(a) > 0
            FROM Alocacao a
            WHERE a.turma.id = :turmaId
              AND a.diaSemana = :diaSemana
              AND a.blocoHorario.horaInicio < :horaFim
              AND a.blocoHorario.horaFim > :horaInicio
              AND (:alocacaoId IS NULL OR a.id <> :alocacaoId)
            """)
    boolean existsConflitoTurmaHorario(
            @Param("turmaId") Long turmaId,
            @Param("diaSemana") DiaSemana diaSemana,
            @Param("horaInicio") LocalTime horaInicio,
            @Param("horaFim") LocalTime horaFim,
            @Param("alocacaoId") Long alocacaoId);

    /**
     * REGRA DE DUPLICIDADE: "A alocação já existe com os mesmos vínculos?"
     * Verifica se já existe alocação com os mesmos ids de turma, disciplina, sala,
     * dia da semana e horário.
     */
    boolean existsByTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioId(
            Long turmaId,
            Long disciplinaId,
            Long salaId,
            DiaSemana diaSemana,
            Long blocoHorarioId);

    /**
     * REGRA DE DUPLICIDADE (ATUALIZAÇÃO):
     * mesma verificação de duplicidade, desconsiderando a própria alocação em
     * edição.
     */
    boolean existsByTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioIdAndIdNot(
            Long turmaId,
            Long disciplinaId,
            Long salaId,
            DiaSemana diaSemana,
            Long blocoHorarioId,
            Long alocacaoId);

    /* busca personalizada: */
    @Query("SELECT a FROM Alocacao a WHERE " +
            "(:turmaId IS NULL OR a.turma.id = :turmaId) AND " +
            "(:disciplinaId IS NULL OR a.disciplina.id = :disciplinaId) AND " +
            "(:salaId IS NULL OR a.sala.id = :salaId) AND " +
            "(:professorId IS NULL OR a.professor.id = :professorId) AND " +
            "(:diaSemana IS NULL OR a.diaSemana = :diaSemana) AND " +
            "(:blocoHorarioId IS NULL OR a.blocoHorario.id = :blocoHorarioId) AND " +
            "(:quadroHorarioId IS NULL OR a.quadroHorario.id = :quadroHorarioId) AND " +
            "(:cursoId IS NULL OR a.quadroHorario.curso.id = :cursoId)")
    Page<Alocacao> buscarPorFiltros(
            @Param("turmaId") Long turmaId,
            @Param("disciplinaId") Long disciplinaId,
            @Param("salaId") Long salaId,
            @Param("professorId") Long professorId,
            @Param("diaSemana") DiaSemana diaSemana,
            @Param("blocoHorarioId") Long blocoHorarioId,
            @Param("quadroHorarioId") Long quadroHorarioId,
            @Param("cursoId") Long cursoId,
            Pageable pageable);


    /* existence checks used by delete validations */
    boolean existsByDisciplinaId(Long disciplinaId);

    boolean existsBySalaId(Long salaId);

    List<Alocacao> findBySalaId(Long salaId);

    List<Alocacao> findByBlocoHorarioId(Long blocoHorarioId);

    boolean existsByTurmaId(Long turmaId);

    boolean existsByProfessorId(Long professorId);

    /* metodo para a implementação da validação das 11h e carga horaria maxima: */
    List<Alocacao> findByProfessorIdAndDiaSemana(
        Long professorId,
        DiaSemana diaSemana);

    List<Alocacao> findByProfessorId(Long professorId);

    @Query("""
                SELECT a
                FROM Alocacao a
                WHERE a.professor.id = :professorId
                  AND a.diaSemana = :diaSemana
                ORDER BY a.blocoHorario.horaFim DESC
            """)
    List<Alocacao> buscarUltimaAulaDoDia(
            Long professorId,
            DiaSemana diaSemana);

    List<Alocacao> findByQuadroHorarioId(
            Long quadroHorarioId);

    @Query("""
            SELECT a FROM Alocacao a
            JOIN FETCH a.blocoHorario
            JOIN FETCH a.disciplina
            JOIN FETCH a.sala
            LEFT JOIN FETCH a.professor
            WHERE a.quadroHorario.id IN :quadroIds
            """)
    List<Alocacao> buscarParaPdfAnual(@Param("quadroIds") List<Long> quadroIds);

    // Para validar a carga horária total da disciplina no quadro horário,
    // precisamos
    // somar a duração de todas as alocações daquela disciplina e quadro horário:

    @Query("""
            SELECT COALESCE(SUM(a.blocoHorario.duracao), 0)
            FROM Alocacao a
            WHERE a.disciplina.id = :disciplinaId
            AND a.quadroHorario.id = :quadroHorarioId
            """)
    int somarDuracaoPorDisciplinaEQuadro(
            @Param("disciplinaId") Long disciplinaId,
            @Param("quadroHorarioId") Long quadroHorarioId);

    @Query("""
            SELECT COALESCE(SUM(a.blocoHorario.duracao), 0)
            FROM Alocacao a
            WHERE a.disciplina.id = :disciplinaId
            AND a.quadroHorario.id = :quadroHorarioId
            AND a.id <> :alocacaoId
            """)
    int somarDuracaoPorDisciplinaEQuadroHorarioEIdNot(
            @Param("disciplinaId") Long disciplinaId,
            @Param("quadroHorarioId") Long quadroHorarioId,
            @Param("alocacaoId") Long alocacaoId);

    @Query("""
            SELECT a
            FROM Alocacao a
            JOIN FETCH a.quadroHorario q
            JOIN FETCH q.curso c
            JOIN FETCH a.turma t
            JOIN FETCH a.disciplina d
            JOIN FETCH a.sala s
            JOIN FETCH a.blocoHorario b
            WHERE c.id = :cursoId
              AND q.id = :quadroId
            ORDER BY t.ano ASC, t.periodo ASC, t.id ASC, a.diaSemana ASC, b.horaInicio ASC
            """)
    List<Alocacao> buscarAlocacoesGradeCurso(
            @Param("cursoId") Long cursoId,
            @Param("quadroId") Long quadroId);

    @Query("""
            SELECT a
            FROM Alocacao a
            JOIN FETCH a.quadroHorario q
            JOIN FETCH q.curso c
            JOIN FETCH a.turma t
            JOIN FETCH a.disciplina d
            JOIN FETCH a.sala s
            JOIN FETCH a.blocoHorario b
            WHERE c.id = :cursoId
              AND t.id = :turmaId
              AND q.id = :quadroId
            ORDER BY a.diaSemana ASC, b.horaInicio ASC
            """)
    List<Alocacao> buscarAlocacoesGradeTurma(
            @Param("cursoId") Long cursoId,
            @Param("turmaId") Long turmaId,
            @Param("quadroId") Long quadroId);

}
