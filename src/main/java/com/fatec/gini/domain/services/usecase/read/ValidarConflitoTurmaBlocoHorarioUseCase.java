package com.fatec.gini.domain.services.usecase.read;

import org.springframework.stereotype.Service;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.infrastructure.repositories.AlocacaoRepository;
import com.fatec.gini.web.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * <p>
 * Valida:
 * </p>
 * <ul>
 * <li>a mesma turma não pode ter duas disciplinas no mesmo dia e horário</li>
 * <li>não pode haver sobreposição de aula para a turma</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ValidarConflitoTurmaBlocoHorarioUseCase {
    private final  AlocacaoRepository repository;

    public void executar(Alocacao entity) {
        // Conflito por sobreposição real de horário no mesmo dia (não pelo id
        // do bloco); na edição, a própria alocação é ignorada.
        var bloco = entity.getBlocoHorario();
        var periodo = PeriodoReferencia.de(entity);
        boolean conflito = repository.existsConflitoTurmaHorario(
                entity.getTurma().getId(), entity.getDiaSemana(),
                bloco.getHoraInicio(), bloco.getHoraFim(), entity.getId(),
                periodo.inicioConsulta(), periodo.fimConsulta());

        if (conflito) {
            throw new BusinessException("A turma já possui uma alocação neste dia/horário");
        }
    }

}
