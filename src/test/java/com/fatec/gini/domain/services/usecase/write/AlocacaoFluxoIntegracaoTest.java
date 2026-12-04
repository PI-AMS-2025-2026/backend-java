package com.fatec.gini.domain.services.usecase.write;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

import com.fatec.gini.domain.entities.Alocacao;
import com.fatec.gini.domain.entities.BlocoHorario;
import com.fatec.gini.domain.entities.DiaSemana;
import com.fatec.gini.domain.entities.DisponibilidadeProfessor;
import com.fatec.gini.domain.entities.ProfessorDisciplina;
import com.fatec.gini.domain.entities.Turma;
import com.fatec.gini.domain.entities.QuadroHorario;
import com.fatec.gini.domain.entities.PeriodoAtividadeQuadro;
import com.fatec.gini.domain.services.QuadroHorarioService;
import com.fatec.gini.domain.services.AlocacaoService;
import com.fatec.gini.domain.services.usecase.read.PeriodoReferencia;
import com.fatec.gini.dto.alocacao.AlocacaoRequest;
import com.fatec.gini.dto.id.LongDTO;
import com.fatec.gini.dto.quadroHorario.QuadroHorarioRequest;
import com.fatec.gini.domain.models.Status;
import com.fatec.gini.domain.models.TipoPeridoAtividadeQuadro;
import com.fatec.gini.infrastructure.repositories.AlocacaoRepository;
import com.fatec.gini.infrastructure.repositories.DisciplinaRepository;
import com.fatec.gini.infrastructure.repositories.SalaRepository;
import com.fatec.gini.infrastructure.repositories.TurmaRepository;
import com.fatec.gini.infrastructure.repositories.ProfessorRepository;
import com.fatec.gini.infrastructure.repositories.DisponibilidadeProfessorRepository;
import com.fatec.gini.infrastructure.repositories.ProfessorDisciplinaRepository;
import com.fatec.gini.infrastructure.repositories.BlocoHorarioRepository;
import com.fatec.gini.infrastructure.repositories.QuadroHorarioRepository;
import com.fatec.gini.web.exception.BusinessException;
import com.fatec.gini.web.exception.AlocacaoLoteException;

@SpringBootTest(properties = "app.security.authorization.enabled=false")
@ActiveProfiles("test")
@Transactional
class AlocacaoFluxoIntegracaoTest {

    @Autowired private CriarAlocacaoUseCase criarAlocacao;
    @Autowired private AtualizarAlocacaoUseCase atualizarAlocacao;
    @Autowired private AlocacaoRepository alocacoes;
    @Autowired private TurmaRepository turmas;
    @Autowired private DisciplinaRepository disciplinas;
    @Autowired private SalaRepository salas;
    @Autowired private ProfessorRepository professores;
    @Autowired private DisponibilidadeProfessorRepository disponibilidades;
    @Autowired private ProfessorDisciplinaRepository professorDisciplinas;
    @Autowired private BlocoHorarioRepository blocos;
    @Autowired private QuadroHorarioRepository quadros;
    @Autowired private EntityManager entityManager;
    @Autowired private QuadroHorarioService quadroService;
    @Autowired private AlocacaoService alocacaoService;

    @BeforeEach
    void isolarCenarioDeAlocacoes() {
        alocacoes.deleteAll();
    }

    @Test
    void persisteTurmaAssociadaAoQuadro() {
        var turma = turmas.findAll().stream()
                .filter(item -> item.getCurso().getNome().equals("Analise e Desenvolvimento de Sistemas"))
                .findFirst()
                .orElseThrow();
        var quadro = quadros.findAll().stream()
                .filter(item -> item.getCurso().getId().equals(turma.getCurso().getId()))
                .filter(item -> item.getStatus() == Status.ATIVO)
                .findFirst()
                .orElseThrow();

        quadro.setTurma(turma);
        quadros.saveAndFlush(quadro);
        entityManager.clear();

        var carregado = quadros.findById(quadro.getId()).orElseThrow();
        assertThat(carregado.getTurma().getId()).isEqualTo(turma.getId());
    }

    @Test
    void criaVersoesIndependentesParaTurmasDoMesmoCurso() {
        var primeira = turmas.findAll().stream()
                .filter(t -> t.getCurso().getNome().equals("Analise e Desenvolvimento de Sistemas"))
                .findFirst().orElseThrow();
        var curso = primeira.getCurso();
        primeira = new Turma();
        primeira.setCurso(curso);
        primeira.setAno(9998);
        primeira.setPeriodo(1);
        primeira.setCodigo("teste-9998");
        primeira.setNumeroAlunos(20);
        primeira = turmas.saveAndFlush(primeira);
        var periodo = quadros.findAll().stream()
                .filter(q -> q.getCurso().getId().equals(curso.getId()))
                .filter(q -> q.getPeriodoAtividadeQuadro().getStatus() == Status.ATIVO)
                .findFirst().orElseThrow().getPeriodoAtividadeQuadro();
        var segunda = new Turma();
        segunda.setCurso(primeira.getCurso());
        segunda.setAno(9999);
        segunda.setPeriodo(1);
        segunda.setCodigo("teste-9999");
        segunda.setNumeroAlunos(20);
        segunda = turmas.saveAndFlush(segunda);

        var cursoId = new LongDTO(primeira.getCurso().getId());
        var periodoId = new LongDTO(periodo.getId());
        var a1 = quadroService.criar(new QuadroHorarioRequest(1, Status.ATIVO, cursoId, new LongDTO(primeira.getId()), periodoId));
        var b1 = quadroService.criar(new QuadroHorarioRequest(1, Status.ATIVO, cursoId, new LongDTO(segunda.getId()), periodoId));
        assertThat(a1.versao()).isEqualTo(1);
        assertThat(b1.versao()).isEqualTo(1);
        assertThat(a1.turma().id()).isEqualTo(primeira.getId());
        assertThat(b1.turma().id()).isEqualTo(segunda.getId());
        quadroService.inativar(a1.id());
        var a2 = quadroService.criar(new QuadroHorarioRequest(1, Status.ATIVO, cursoId, new LongDTO(primeira.getId()), periodoId));
        assertThat(a2.versao()).isEqualTo(2);
        assertThat(quadros.findTopByTurmaIdAndPeriodoAtividadeQuadroIdOrderByVersaoDesc(segunda.getId(), periodo.getId()).orElseThrow().getVersao()).isEqualTo(1);
        var historico = quadroService.listar(cursoId.id(), primeira.getId(), periodoId.id(), null, null, null, null, 0, 20);
        assertThat(historico.content()).extracting(q -> q.id()).containsExactlyInAnyOrder(a1.id(), a2.id());
        assertThat(quadroService.buscarPorId(a1.id()).versao()).isEqualTo(1);
        var outroPeriodo = new PeriodoAtividadeQuadro();
        outroPeriodo.setAno(9999);
        outroPeriodo.setPeriodo(1);
        outroPeriodo.setDataInicio(java.time.LocalDate.of(9999, 1, 1));
        outroPeriodo.setDataFim(java.time.LocalDate.of(9999, 6, 30));
        outroPeriodo.setStatus(Status.ATIVO);
        outroPeriodo.setTipoPeridoAtividadeQuadro(periodo.getTipoPeridoAtividadeQuadro());
        entityManager.persist(outroPeriodo);
        entityManager.flush();
        var novaVigencia = quadroService.criar(new QuadroHorarioRequest(1, Status.ATIVO, cursoId,
                new LongDTO(primeira.getId()), new LongDTO(outroPeriodo.getId())));
        assertThat(novaVigencia.versao()).isEqualTo(1);
        assertThat(quadroService.listar(cursoId.id(), primeira.getId(), periodoId.id(), null, null,
                null, null, 0, 20).content()).hasSize(2);
    }

    @Test
    void criaAlocacaoComTipoDeSalaCompativelNoFluxoCompleto() {
        var sala = salas.findById(5L).orElseThrow();
        var disciplina = disciplinas.findById(4L).orElseThrow();
        assertThat(sala.getTipoSala().getId()).isEqualTo(disciplina.getTipoSala().getId());

        Alocacao alocacao = alocacao(sala.getId());
        Alocacao salva = criarAlocacao.executar(alocacao, 1L);

        assertThat(salva.getId()).isNotNull();
        assertThat(alocacoes.findById(salva.getId())).isPresent();
    }

    @Test
    void rejeitaSalaDeTipoDiferente() {
        assertThatThrownBy(() -> criarAlocacao.executar(alocacao(1L), 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("incompatível com o tipo de sala");
    }

    @Test
    void identificaSegundaAulaDoLoteQuandoSalaForIncompativel() {
        long quadroId = alocacao(5L).getQuadroHorario().getId();
        var valida = new AlocacaoRequest(1L, 4L, 5L, 5L, DiaSemana.SEGUNDA, 1L, quadroId, 1L);
        var invalida = new AlocacaoRequest(1L, 4L, 1L, 5L, DiaSemana.QUARTA, 1L, quadroId, 1L);

        assertThatThrownBy(() -> alocacaoService.criarLote(List.of(valida, invalida)))
                .isInstanceOfSatisfying(AlocacaoLoteException.class, erro -> {
                    assertThat(erro.getIndice()).isEqualTo(1);
                    assertThat(erro.getCause()).isInstanceOf(BusinessException.class)
                            .hasMessageContaining("incompatível com o tipo de sala");
                });
    }

    @Test
    void permiteEditarSemConfundirAPropriaAlocacaoComConflito() {
        Long id = criarAlocacao.executar(alocacao(5L), 1L).getId();

        Alocacao atualizada = atualizarAlocacao.executar(id, alocacao(5L), 1L);

        assertThat(atualizada.getId()).isEqualTo(id);
    }

    @Test
    void rejeitaTrocaParaSalaOcupadaMesmoComTipoCompativel() {
        professorDisciplinas.save(new ProfessorDisciplina(
                professores.findById(4L).orElseThrow(),
                disciplinas.findById(4L).orElseThrow()));
        disponibilidades.save(new DisponibilidadeProfessor(
                professores.findById(4L).orElseThrow(),
                DiaSemana.SEGUNDA,
                blocos.findById(1L).orElseThrow()));
        criarAlocacao.executar(
                alocacao(5L, 4L, 2L, 4L, DiaSemana.SEGUNDA, 1L, 2L),
                1L);
        Long id = criarAlocacao.executar(alocacao(5L), 1L).getId();

        assertThatThrownBy(() -> atualizarAlocacao.executar(id, alocacao(2L), 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("já está ocupada");
    }

    @Test
    void criaTresExemplosAdicionaisSemConflitoEntreSi() {
        criarAlocacao.executar(alocacao(5L), 1L);

        var exemplos = new Alocacao[] {
                alocacao(2L, 2L, 1L, 1L, DiaSemana.TERÇA, 7L, 1L),
                alocacao(2L, 15L, 2L, 2L, DiaSemana.SEGUNDA, 7L, 1L),
                alocacao(1L, 4L, 5L, 5L, DiaSemana.TERÇA, 1L, 2L)
        };

        for (Alocacao exemplo : exemplos) {
            var salva = criarAlocacao.executar(exemplo, 1L);
            assertThat(salva.getId()).isNotNull();
            assertThat(alocacoes.findById(salva.getId())).isPresent();
        }
    }

    @Test
    void persisteProfessorSelecionadoEntreVinculados() {
        var professor = professores.findById(4L).orElseThrow();
        professorDisciplinas.save(new ProfessorDisciplina(professor, disciplinas.findById(4L).orElseThrow()));
        disponibilidades.save(new DisponibilidadeProfessor(professor, DiaSemana.SEGUNDA, blocos.findById(1L).orElseThrow()));
        var salva = criarAlocacao.executar(alocacao(1L, 4L, 5L, 4L, DiaSemana.SEGUNDA, 1L, 2L), 1L);
        entityManager.flush();
        entityManager.clear();
        assertThat(alocacoes.findById(salva.getId()).orElseThrow().getProfessor().getId()).isEqualTo(4L);
    }

    /*
     * Blocos de 45 e 50 minutos se sobrepõem sem terem o mesmo id. O bloco 1
     * do data.sql é 13:20-14:10 (50 min); o de teste, 13:30-14:15 (45 min).
     */
    private BlocoHorario blocoSobrepostoAoBloco1() {
        var bloco = blocos.findById(1L).orElseThrow();
        assertThat(bloco.getHoraInicio()).isEqualTo(LocalTime.of(13, 20));
        assertThat(bloco.getHoraFim()).isEqualTo(LocalTime.of(14, 10));
        return blocos.saveAndFlush(new BlocoHorario(LocalTime.of(13, 30), LocalTime.of(14, 15), 45));
    }

    @Test
    void consultasDeConflitoConsideramSobreposicaoRealDeHorario() {
        var salva = criarAlocacao.executar(alocacao(5L), 1L);
        entityManager.flush();

        var dia = DiaSemana.SEGUNDA;
        var sobreposto = new LocalTime[] { LocalTime.of(13, 30), LocalTime.of(14, 15) };
        var encostado = new LocalTime[] { LocalTime.of(14, 10), LocalTime.of(15, 0) };
        var antes = new LocalTime[] { LocalTime.of(12, 30), LocalTime.of(13, 20) };

        assertThat(alocacoes.existsConflitoSalaHorario(5L, dia, sobreposto[0], sobreposto[1], null, PeriodoReferencia.SEM_FILTRO.inicioConsulta(), PeriodoReferencia.SEM_FILTRO.fimConsulta())).isTrue();
        assertThat(alocacoes.existsConflitoTurmaHorario(1L, dia, sobreposto[0], sobreposto[1], null, PeriodoReferencia.SEM_FILTRO.inicioConsulta(), PeriodoReferencia.SEM_FILTRO.fimConsulta())).isTrue();
        assertThat(alocacoes.existsConflitoProfessorHorario(5L, dia, sobreposto[0], sobreposto[1], null, PeriodoReferencia.SEM_FILTRO.inicioConsulta(), PeriodoReferencia.SEM_FILTRO.fimConsulta())).isTrue();

        // Intervalos apenas encostados não conflitam.
        assertThat(alocacoes.existsConflitoSalaHorario(5L, dia, encostado[0], encostado[1], null, PeriodoReferencia.SEM_FILTRO.inicioConsulta(), PeriodoReferencia.SEM_FILTRO.fimConsulta())).isFalse();
        assertThat(alocacoes.existsConflitoSalaHorario(5L, dia, antes[0], antes[1], null, PeriodoReferencia.SEM_FILTRO.inicioConsulta(), PeriodoReferencia.SEM_FILTRO.fimConsulta())).isFalse();
        // Outro dia não conflita.
        assertThat(alocacoes.existsConflitoSalaHorario(5L, DiaSemana.TERÇA, sobreposto[0], sobreposto[1], null, PeriodoReferencia.SEM_FILTRO.inicioConsulta(), PeriodoReferencia.SEM_FILTRO.fimConsulta()))
                .isFalse();
        // Na edição, a própria alocação é ignorada.
        assertThat(alocacoes.existsConflitoSalaHorario(5L, dia, sobreposto[0], sobreposto[1], salva.getId(), PeriodoReferencia.SEM_FILTRO.inicioConsulta(), PeriodoReferencia.SEM_FILTRO.fimConsulta()))
                .isFalse();
    }

    @Test
    void rejeitaSalaOcupadaPorBlocoDeOutraDuracaoQueSeSobrepoe() {
        var bloco45 = blocoSobrepostoAoBloco1();
        var professor = professores.findById(4L).orElseThrow();
        professorDisciplinas.save(new ProfessorDisciplina(professor, disciplinas.findById(4L).orElseThrow()));
        disponibilidades.save(new DisponibilidadeProfessor(professor, DiaSemana.SEGUNDA, bloco45));
        criarAlocacao.executar(alocacao(5L), 1L);

        assertThatThrownBy(() -> criarAlocacao.executar(
                alocacao(5L, 4L, 5L, 4L, DiaSemana.SEGUNDA, bloco45.getId(), 2L), 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("já está ocupada");
    }

    @Test
    void rejeitaTurmaEProfessorEmBlocoDeOutraDuracaoQueSeSobrepoe() {
        var bloco45 = blocoSobrepostoAoBloco1();
        var professor5 = professores.findById(5L).orElseThrow();
        disponibilidades.save(new DisponibilidadeProfessor(professor5, DiaSemana.SEGUNDA, bloco45));
        criarAlocacao.executar(alocacao(5L), 1L);

        // Mesmo professor (5), outra turma (5), outra sala (2).
        assertThatThrownBy(() -> criarAlocacao.executar(
                alocacao(5L, 4L, 2L, 5L, DiaSemana.SEGUNDA, bloco45.getId(), 2L), 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Professor já está alocado");

        // Mesma turma (1), outro professor (4), outra sala (2).
        var professor4 = professores.findById(4L).orElseThrow();
        professorDisciplinas.save(new ProfessorDisciplina(professor4, disciplinas.findById(4L).orElseThrow()));
        disponibilidades.save(new DisponibilidadeProfessor(professor4, DiaSemana.SEGUNDA, bloco45));
        assertThatThrownBy(() -> criarAlocacao.executar(
                alocacao(1L, 4L, 2L, 4L, DiaSemana.SEGUNDA, bloco45.getId(), 2L), 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("turma já possui");
    }

    @Test
    void aceitaBlocoQueApenasEncostaNoOcupado() {
        var professor = professores.findById(4L).orElseThrow();
        var bloco2 = blocos.findById(2L).orElseThrow();
        assertThat(bloco2.getHoraInicio()).isEqualTo(LocalTime.of(14, 10));
        professorDisciplinas.save(new ProfessorDisciplina(professor, disciplinas.findById(4L).orElseThrow()));
        disponibilidades.save(new DisponibilidadeProfessor(professor, DiaSemana.SEGUNDA, bloco2));
        criarAlocacao.executar(alocacao(5L), 1L);

        var salva = criarAlocacao.executar(alocacao(5L, 4L, 5L, 4L, DiaSemana.SEGUNDA, 2L, 2L), 1L);

        assertThat(salva.getId()).isNotNull();
    }

    /*
     * Cópia de quadro e períodos: só alocações de quadros ATIVOS com período
     * sobreposto em datas ocupam horário. Os quadros dos testes ficam no
     * período 2026/2 (ago-dez) do data.sql; 2026/1 (fev-jun) não se sobrepõe a
     * ele e um ANUAL 2026 (fev-dez) se sobrepõe.
     */
    private PeriodoAtividadeQuadro periodo(int ano, int numero, TipoPeridoAtividadeQuadro tipo,
            LocalDate inicio, LocalDate fim) {
        return entityManager.createQuery("""
                SELECT p FROM PeriodoAtividadeQuadro p
                WHERE p.ano = :ano AND p.periodo = :periodo AND p.tipoPeridoAtividadeQuadro = :tipo
                """, PeriodoAtividadeQuadro.class)
                .setParameter("ano", ano).setParameter("periodo", numero).setParameter("tipo", tipo)
                .getResultStream().findFirst().orElseGet(() -> {
                    var novo = new PeriodoAtividadeQuadro(ano, numero, inicio, fim, Status.ATIVO);
                    novo.setTipoPeridoAtividadeQuadro(tipo);
                    entityManager.persist(novo);
                    entityManager.flush();
                    return novo;
                });
    }

    private PeriodoAtividadeQuadro periodoAnualSobreposto() {
        return periodo(2026, 1, TipoPeridoAtividadeQuadro.ANUAL, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 12, 18));
    }

    private PeriodoAtividadeQuadro periodoSemSobreposicao() {
        var periodo = periodo(2026, 1, TipoPeridoAtividadeQuadro.SEMESTRAL, null, null);
        var referencia = quadros.findById(2L).orElseThrow().getPeriodoAtividadeQuadro();
        assertThat(periodo.getDataFim()).isBefore(referencia.getDataInicio());
        return periodo;
    }

    private QuadroHorario quadroAtivo(Long turmaId, PeriodoAtividadeQuadro periodo) {
        var turma = turmas.findById(turmaId).orElseThrow();
        var quadro = new QuadroHorario(1, Status.ATIVO);
        quadro.setTurma(turma);
        quadro.setCurso(turma.getCurso());
        quadro.setPeriodoAtividadeQuadro(periodo);
        quadro.setDataCriacao(java.time.LocalDateTime.now());
        return quadros.saveAndFlush(quadro);
    }

    private Alocacao alocacaoNoQuadro(Alocacao base, QuadroHorario quadro) {
        return new Alocacao(base.getTurma(), base.getDisciplina(), base.getSala(), base.getProfessor(),
                base.getDiaSemana(), base.getBlocoHorario(), quadro);
    }

    private QuadroHorarioRequest requisicaoCopia(QuadroHorario origem, PeriodoAtividadeQuadro destino) {
        return new QuadroHorarioRequest(1, Status.ATIVO, new LongDTO(origem.getCurso().getId()),
                new LongDTO(origem.getTurma().getId()), new LongDTO(destino.getId()));
    }

    private void vincularProfessor4AoBlocoDeSegunda(Long blocoId) {
        var professor = professores.findById(4L).orElseThrow();
        var disciplina = disciplinas.findById(4L).orElseThrow();
        if (!professorDisciplinas.existsByProfessorIdAndDisciplinaId(4L, 4L)) {
            professorDisciplinas.save(new ProfessorDisciplina(professor, disciplina));
        }
        disponibilidades.save(new DisponibilidadeProfessor(professor, DiaSemana.SEGUNDA,
                blocos.findById(blocoId).orElseThrow()));
    }

    @Test
    void novaVersaoNoMesmoPeriodoPodeSerEditadaApesarDaVersaoInativa() {
        vincularProfessor4AoBlocoDeSegunda(1L);
        vincularProfessor4AoBlocoDeSegunda(2L);
        var aulaA = criarAlocacao.executar(alocacao(5L), 1L);                                   // bloco 1
        criarAlocacao.executar(alocacao(1L, 4L, 5L, 4L, DiaSemana.SEGUNDA, 2L, 2L), 1L);       // bloco 2
        var v1 = aulaA.getQuadroHorario();
        entityManager.flush();

        quadroService.inativar(v1.getId());
        var v2 = quadroService.copiar(v1.getId(), requisicaoCopia(v1, v1.getPeriodoAtividadeQuadro()));
        entityManager.flush();
        var copiadas = alocacoes.findByQuadroHorarioId(v2.id());
        assertThat(copiadas).hasSize(2);
        var aulaA2 = copiadas.stream().filter(a -> a.getBlocoHorario().getId().equals(1L)).findFirst().orElseThrow();
        var aulaB2 = copiadas.stream().filter(a -> a.getBlocoHorario().getId().equals(2L)).findFirst().orElseThrow();

        // Editar no próprio lugar: a "gêmea" da v1 (inativa) não conta como conflito nem duplicidade.
        assertThat(atualizarAlocacao.executar(aulaA2.getId(), alocacao(5L), 1L).getId()).isEqualTo(aulaA2.getId());

        // A carga do professor não soma a versão inativa.
        var periodoV1 = v1.getPeriodoAtividadeQuadro();
        assertThat(alocacoes.findAtivasPorProfessorEDia(5L, DiaSemana.SEGUNDA,
                periodoV1.getDataInicio(), periodoV1.getDataFim())).hasSize(1);

        // Mover B para o horário que A ocupa na v1 (inativa), depois de tirar A da v2.
        alocacoes.deleteById(aulaA2.getId());
        entityManager.flush();
        var movida = atualizarAlocacao.executar(aulaB2.getId(),
                alocacao(1L, 4L, 5L, 4L, DiaSemana.SEGUNDA, 1L, 2L), 1L);
        assertThat(movida.getBlocoHorario().getId()).isEqualTo(1L);
    }

    @Test
    void copiaAtivaParaPeriodoSemSobreposicaoPodeSerEditada() {
        var aula = criarAlocacao.executar(alocacao(5L), 1L);
        var origem = aula.getQuadroHorario();
        entityManager.flush();

        var copia = quadroService.copiar(origem.getId(), requisicaoCopia(origem, periodoSemSobreposicao()));
        entityManager.flush();
        var quadroCopia = quadros.findById(copia.id()).orElseThrow();
        var copiada = alocacoes.findByQuadroHorarioId(copia.id()).getFirst();

        // A origem continua ATIVA, mas em outro período: não ocupa o horário da cópia.
        assertThat(origem.getStatus()).isEqualTo(Status.ATIVO);
        var editada = atualizarAlocacao.executar(copiada.getId(), alocacaoNoQuadro(alocacao(5L), quadroCopia), 1L);
        assertThat(editada.getId()).isEqualTo(copiada.getId());
    }

    @Test
    void periodosQueSeSobrepoemContinuamConflitando() {
        vincularProfessor4AoBlocoDeSegunda(1L);
        criarAlocacao.executar(alocacao(5L), 1L);                     // turma 1, sala 5, segunda, bloco 1 (2026/2)

        // Turma 5 num quadro ANUAL 2026 (fev-dez), mesma sala e horário: conflito.
        var anual = quadroAtivo(5L, periodoAnualSobreposto());
        assertThatThrownBy(() -> criarAlocacao.executar(
                alocacaoNoQuadro(alocacao(5L, 4L, 5L, 4L, DiaSemana.SEGUNDA, 1L, 2L), anual), 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("já está ocupada");

        // Mesma situação num período sem sobreposição (2026/1, fev-jun): aceita.
        quadros.delete(anual);
        var semestreAnterior = quadroAtivo(5L, periodoSemSobreposicao());
        var salva = criarAlocacao.executar(
                alocacaoNoQuadro(alocacao(5L, 4L, 5L, 4L, DiaSemana.SEGUNDA, 1L, 2L), semestreAnterior), 1L);
        assertThat(salva.getId()).isNotNull();
    }

    @Test
    void recusaCopiarQuadroAtivoParaPeriodoQueSeSobrepoe() {
        var origem = criarAlocacao.executar(alocacao(5L), 1L).getQuadroHorario();
        entityManager.flush();

        assertThatThrownBy(() -> quadroService.copiar(origem.getId(), requisicaoCopia(origem, periodoAnualSobreposto())))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Inative o quadro de origem");
    }

    private Alocacao alocacao(Long salaId) {
        return alocacao(1L, 4L, salaId, 5L, DiaSemana.SEGUNDA, 1L, 2L);
    }

    private Alocacao alocacao(Long turmaId, Long disciplinaId, Long salaId, Long professorId,
            DiaSemana dia, Long blocoId, Long quadroId) {
        var turma = turmas.findById(turmaId).orElseThrow();
        var original = quadros.findById(quadroId).orElseThrow();
        var quadro = quadros.findAll().stream()
                .filter(q -> q.getStatus() == Status.ATIVO && q.getTurma() != null)
                .filter(q -> q.getTurma().getId().equals(turmaId))
                .filter(q -> q.getPeriodoAtividadeQuadro().getId().equals(original.getPeriodoAtividadeQuadro().getId()))
                .findFirst().orElseGet(() -> {
                    var criado = new QuadroHorario(1, Status.ATIVO);
                    criado.setTurma(turma);
                    criado.setCurso(turma.getCurso());
                    criado.setPeriodoAtividadeQuadro(original.getPeriodoAtividadeQuadro());
                    criado.setDataCriacao(java.time.LocalDateTime.now());
                    return quadros.saveAndFlush(criado);
                });
        return new Alocacao(
                turma,
                disciplinas.findById(disciplinaId).orElseThrow(),
                salas.findById(salaId).orElseThrow(),
                professores.findById(professorId).orElseThrow(),
                dia,
                blocos.findById(blocoId).orElseThrow(),
                quadro);
    }
}
