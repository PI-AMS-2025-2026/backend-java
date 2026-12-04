package com.fatec.gini.domain.services.usecase.read;

import org.springframework.stereotype.Service;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.infrastructure.repositories.AlocacaoRepository;
import com.fatec.gini.web.exception.BusinessException;

import lombok.RequiredArgsConstructor;

/**
 * Valida a duplicidade de alocações na criação de registros.
 * 
 * <p>
 * Responsável por impedir o cadastro de alocações duplicadas, verificando
 * se já existe outra alocação com a mesma combinação de dados de negócio.
 * </p>
 * 
 * <p>
 * <strong>Critério de duplicidade:</strong> A validação compara a assinatura
 * de negócio da alocação (não apenas o ID, que é normalmente gerado), levando
 * em conta os seguintes campos:
 * </p>
 * 
 * <ul>
 * <li>turma</li>
 * <li>disciplina</li>
 * <li>sala</li>
 * <li>usuário/professor</li>
 * <li>diaSemana</li>
 * <li>horário</li>
 * <li>quadroHorario (a duplicidade é sempre dentro do mesmo quadro)</li>
 * </ul>
 * 
 * <p>
 * Se todos os campos relevantes forem idênticos a outra alocação existente,
 * a operação é considerada duplicada e deve ser rejeitada.
 * </p>
 */
@Service
@RequiredArgsConstructor
public class ValidarDuplicidadeAlocacaoUseCase {

    private final AlocacaoRepository alocacaoRepository;

    public void executarCriacao(Alocacao entity) {
        boolean existeDuplicidade = alocacaoRepository
                .existsByQuadroHorarioIdAndTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioId(
                        entity.getQuadroHorario().getId(),
                        entity.getTurma().getId(),
                        entity.getDisciplina().getId(),
                        entity.getSala().getId(),
                        entity.getDiaSemana(),
                        entity.getBlocoHorario().getId());

        if (existeDuplicidade) {
            throw new BusinessException("Já existe uma alocação cadastrada com os mesmos dados informados.");
        }

    }

    public void executarAtualizacao(Alocacao entity) {
        boolean existeDuplicidade = alocacaoRepository
                .existsByQuadroHorarioIdAndTurmaIdAndDisciplinaIdAndSalaIdAndDiaSemanaAndBlocoHorarioIdAndIdNot(
                        entity.getQuadroHorario().getId(),
                        entity.getTurma().getId(),
                        entity.getDisciplina().getId(),
                        entity.getSala().getId(),
                        entity.getDiaSemana(),
                        entity.getBlocoHorario().getId(),
                        entity.getId());

        if (existeDuplicidade) {
            throw new BusinessException("Já existe uma alocação cadastrada com os mesmos dados informados.");
        }
    }

 }