package com.fatec.gini.domain.services.usecase.read;

import org.springframework.stereotype.Service;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.infrastructure.repositories.AlocacaoRepository;
import com.fatec.gini.web.exception.BusinessException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ValidarConflitoSalaBlocoHorarioUseCase {

    // Repository responsável pelas consultas de alocação
    private final  AlocacaoRepository repository;

    /**
     * Valida se já existe uma alocação para a mesma sala, no mesmo dia da
     * semana, com horário que se sobrepõe ao do bloco informado (blocos de
     * 45 e 50 minutos podem se sobrepor mesmo tendo ids diferentes). Na
     * edição, a própria alocação é ignorada.
     *
     * Caso exista conflito, uma BusinessException será lançada.
     */
    public void executar(Alocacao entity) {

        var bloco = entity.getBlocoHorario();
        var periodo = PeriodoReferencia.de(entity);
        boolean salaOcupada = repository.existsConflitoSalaHorario(
                entity.getSala().getId(), entity.getDiaSemana(),
                bloco.getHoraInicio(), bloco.getHoraFim(), entity.getId(),
                periodo.inicioConsulta(), periodo.fimConsulta());

        // Lança exceção caso exista conflito de alocação
        if (salaOcupada) {
            throw new BusinessException(
                "A sala selecionada já está ocupada por outra turma neste dia e horário."
            );
        }
    }
}
