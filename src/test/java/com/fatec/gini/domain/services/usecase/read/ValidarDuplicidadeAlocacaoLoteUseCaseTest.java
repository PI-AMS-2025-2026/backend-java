package com.fatec.gini.domain.services.usecase.read;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.when;

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fatec.gini.domain.entities.BlocoHorario;
import com.fatec.gini.domain.entities.DiaSemana;
import com.fatec.gini.dto.alocacao.AlocacaoRequest;
import com.fatec.gini.infrastructure.repositories.BlocoHorarioRepository;
import com.fatec.gini.web.exception.AlocacaoLoteException;

@ExtendWith(MockitoExtension.class)
class ValidarDuplicidadeAlocacaoLoteUseCaseTest {

    // 1: 07:40-08:30 (50 min) | 2: 07:50-08:35 (45 min, sobrepõe o 1) | 3: 08:30-09:20 (encosta no 1)
    private static final long BLOCO_50 = 1L;
    private static final long BLOCO_45_SOBREPOSTO = 2L;
    private static final long BLOCO_SEGUINTE = 3L;

    @Mock
    private BlocoHorarioRepository blocos;

    private ValidarDuplicidadeAlocacaoLoteUseCase useCase;

    @BeforeEach
    void setUp() {
        when(blocos.findAllById(anyIterable())).thenReturn(List.of(
                bloco(BLOCO_50, 7, 40, 8, 30, 50),
                bloco(BLOCO_45_SOBREPOSTO, 7, 50, 8, 35, 45),
                bloco(BLOCO_SEGUINTE, 8, 30, 9, 20, 50)));
        useCase = new ValidarDuplicidadeAlocacaoLoteUseCase(blocos);
    }

    @Test
    void rejeitaMesmaSalaEmBlocosDiferentesQueSeSobrepoem() {
        var lote = List.of(
                req(1L, 10L, 100L, DiaSemana.SEGUNDA, BLOCO_50),
                req(2L, 20L, 100L, DiaSemana.SEGUNDA, BLOCO_45_SOBREPOSTO));

        assertThatThrownBy(() -> useCase.validarDuplicidadesNoLote(lote))
                .isInstanceOfSatisfying(AlocacaoLoteException.class, erro -> {
                    assertThat(erro.getIndice()).isEqualTo(1);
                    assertThat(erro.getCause()).hasMessageContaining("mesma sala");
                });
    }

    @Test
    void rejeitaMesmaTurmaEmBlocosDiferentesQueSeSobrepoem() {
        var lote = List.of(
                req(1L, 10L, 100L, DiaSemana.SEGUNDA, BLOCO_45_SOBREPOSTO),
                req(1L, 20L, 200L, DiaSemana.SEGUNDA, BLOCO_50));

        assertThatThrownBy(() -> useCase.validarDuplicidadesNoLote(lote))
                .isInstanceOfSatisfying(AlocacaoLoteException.class,
                        erro -> assertThat(erro.getCause()).hasMessageContaining("mesma turma"));
    }

    @Test
    void rejeitaMesmoProfessorEmBlocosDiferentesQueSeSobrepoem() {
        var lote = List.of(
                req(1L, 10L, 100L, DiaSemana.SEGUNDA, BLOCO_50),
                req(2L, 10L, 200L, DiaSemana.SEGUNDA, BLOCO_45_SOBREPOSTO));

        assertThatThrownBy(() -> useCase.validarDuplicidadesNoLote(lote))
                .isInstanceOfSatisfying(AlocacaoLoteException.class,
                        erro -> assertThat(erro.getCause()).hasMessageContaining("mesmo professor"));
    }

    @Test
    void aceitaBlocosApenasEncostadosOuEmDiasDiferentes() {
        var lote = List.of(
                req(1L, 10L, 100L, DiaSemana.SEGUNDA, BLOCO_50),
                req(1L, 10L, 100L, DiaSemana.SEGUNDA, BLOCO_SEGUINTE),
                req(1L, 10L, 100L, DiaSemana.TERÇA, BLOCO_45_SOBREPOSTO));

        assertThatCode(() -> useCase.validarDuplicidadesNoLote(lote)).doesNotThrowAnyException();
    }

    private static AlocacaoRequest req(Long turma, Long professor, Long sala, DiaSemana dia, Long bloco) {
        return new AlocacaoRequest(turma, 4L, sala, professor, dia, bloco, 1L, 1L);
    }

    private static BlocoHorario bloco(long id, int hi, int mi, int hf, int mf, int duracao) {
        var bloco = new BlocoHorario(LocalTime.of(hi, mi), LocalTime.of(hf, mf), duracao);
        bloco.setId(id);
        return bloco;
    }
}
