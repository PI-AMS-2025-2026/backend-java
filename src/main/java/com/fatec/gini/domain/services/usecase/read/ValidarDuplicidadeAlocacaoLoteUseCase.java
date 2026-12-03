package com.fatec.gini.domain.services.usecase.read;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fatec.gini.domain.entities.BlocoHorario;
import com.fatec.gini.dto.alocacao.AlocacaoRequest;
import com.fatec.gini.infrastructure.repositories.BlocoHorarioRepository;
import com.fatec.gini.web.exception.AlocacaoLoteException;
import com.fatec.gini.web.exception.ParameterException;

import lombok.RequiredArgsConstructor;

/**
 * Valida, antes de gravar, que as alocações de um mesmo lote não conflitam
 * entre si (mesma turma, professor ou sala no mesmo dia com horários que se
 * sobrepõem).
 *
 * <p>
 * O conflito é pela SOBREPOSIÇÃO REAL de horário, e não pelo id do bloco: há
 * blocos de 45 e de 50 minutos que se sobrepõem (ex.: 07:40-08:30 e
 * 07:50-08:35). Requisições sem dia, sem bloco ou com bloco inexistente são
 * ignoradas aqui; a validação completa de cada alocação as rejeita depois.
 * </p>
 */
@Service
@RequiredArgsConstructor
public class ValidarDuplicidadeAlocacaoLoteUseCase {

    private final BlocoHorarioRepository blocoHorarioRepository;

    @Transactional(readOnly = true)
    public void validarDuplicidadesNoLote(List<AlocacaoRequest> requests) {
        List<Long> idsBlocos = requests.stream()
                .map(AlocacaoRequest::horarioId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, BlocoHorario> blocos = idsBlocos.isEmpty()
                ? Map.of()
                : blocoHorarioRepository.findAllById(idsBlocos).stream()
                        .collect(Collectors.toMap(BlocoHorario::getId, Function.identity()));

        List<Item> anteriores = new ArrayList<>();

        for (int indice = 0; indice < requests.size(); indice++) {
            AlocacaoRequest req = requests.get(indice);
            BlocoHorario bloco = req.horarioId() == null ? null : blocos.get(req.horarioId());
            if (req.diaSemana() == null || bloco == null
                    || bloco.getHoraInicio() == null || bloco.getHoraFim() == null) {
                continue;
            }

            Item atual = new Item(req, bloco);
            List<Item> sobrepostos = anteriores.stream().filter(atual::sobrepoe).toList();

            // 1. Evitar mesma turma em horários sobrepostos no lote
            if (req.turmaId() != null
                    && sobrepostos.stream().anyMatch(o -> req.turmaId().equals(o.req().turmaId()))) {
                throw new AlocacaoLoteException(indice, new ParameterException(
                        "Existem alocações duplicadas para a mesma turma no mesmo horário dentro do lote."));
            }

            // 2. Evitar mesmo professor em horários sobrepostos no lote
            if (req.professorId() != null
                    && sobrepostos.stream().anyMatch(o -> req.professorId().equals(o.req().professorId()))) {
                throw new AlocacaoLoteException(indice, new ParameterException(
                        "Existem alocações duplicadas para o mesmo professor no mesmo horário dentro do lote."));
            }

            // 3. Evitar mesma sala em horários sobrepostos no lote
            if (req.salaId() != null
                    && sobrepostos.stream().anyMatch(o -> req.salaId().equals(o.req().salaId()))) {
                throw new AlocacaoLoteException(indice, new ParameterException(
                        "Existem alocações duplicadas para a mesma sala no mesmo horário dentro do lote."));
            }

            anteriores.add(atual);
        }
    }

    private record Item(AlocacaoRequest req, BlocoHorario bloco) {

        /** Mesmo dia e intervalos [inicio, fim) com interseção. */
        boolean sobrepoe(Item outro) {
            return req.diaSemana() == outro.req().diaSemana()
                    && bloco.getHoraInicio().isBefore(outro.bloco().getHoraFim())
                    && outro.bloco().getHoraInicio().isBefore(bloco.getHoraFim());
        }
    }
}
