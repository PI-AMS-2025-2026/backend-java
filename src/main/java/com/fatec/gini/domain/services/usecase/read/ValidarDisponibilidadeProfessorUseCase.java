package com.fatec.gini.domain.services.usecase.read;

import org.springframework.stereotype.Service;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.domain.entities.BlocoHorario;
import com.fatec.gini.domain.entities.DiaSemana;
import com.fatec.gini.infrastructure.repositories.AlocacaoRepository;
import com.fatec.gini.infrastructure.repositories.DisponibilidadeProfessorRepository;
import com.fatec.gini.web.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * <p>
 * Valida:
 * </p>
 * <ul>
 * <li>professor tem disponibilidade no dia e horário</li>
 * <li>professor não foi alocado em duas aulas no mesmo slot</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ValidarDisponibilidadeProfessorUseCase {

    private final  AlocacaoRepository alocacaoRepository;

    private final  DisponibilidadeProfessorRepository disponibilidadeProfessorRepository;

    public void executar(Alocacao entity) {
        var diaSemana = entity.getDiaSemana();
        var horario = entity.getBlocoHorario().getId();
        var professorId = entity.getProfessor().getId();

        temDisponibilidadeDiaHorario(professorId, diaSemana, horario);
        temSobreposicaoAtividades(professorId, diaSemana, entity.getBlocoHorario(), entity.getId(),
                PeriodoReferencia.de(entity));
    }

    private void temDisponibilidadeDiaHorario(Long professorId, DiaSemana diaSemana, Long horarioId) {
        boolean possuiDisponibilidade = disponibilidadeProfessorRepository
                .verificarDisponibilidadeProfessor(professorId, diaSemana, horarioId);

        if (!possuiDisponibilidade) {
            throw new BusinessException("Professor não possui disponibilidade para o dia e horário informado.");
        }
    }

    /**
     * Conflito pela sobreposição real de horário no mesmo dia, e não pelo id
     * do bloco (blocos de 45 e 50 minutos podem se sobrepor). Na edição, a
     * própria alocação é ignorada. A disponibilidade continua por bloco,
     * porque é cadastrada bloco a bloco.
     */
    private void temSobreposicaoAtividades(Long professorId, DiaSemana diaSemana, BlocoHorario bloco,
            Long alocacaoId, PeriodoReferencia periodo) {
        boolean temSobreposicao = alocacaoRepository.existsConflitoProfessorHorario(
                professorId, diaSemana, bloco.getHoraInicio(), bloco.getHoraFim(), alocacaoId,
                periodo.inicioConsulta(), periodo.fimConsulta());

        if (temSobreposicao) {
            throw new BusinessException("Professor já está alocado em outra turma/disciplina neste dia e horário.");
        }
    }
}
