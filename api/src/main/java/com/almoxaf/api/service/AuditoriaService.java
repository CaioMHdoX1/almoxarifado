package com.almoxaf.api.service;

import com.almoxaf.api.dto.EquipamentoCreateRequestDTO;
import com.almoxaf.api.dto.EquipamentoResponseDTO;
import com.almoxaf.api.exception.RecursoNaoEncontradoException;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.AcaoAuditoria;
import com.almoxaf.api.model.Equipamento;
import com.almoxaf.api.model.Usuario;
import com.almoxaf.api.repository.AuditoriaRepository;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.util.JsonMapperFactory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class AuditoriaService {

    private final AuditoriaRepository auditoriaRepository;
    private final EquipamentoRepository equipamentoRepository;
    private final ObjectMapper jsonMapper = JsonMapperFactory.create();

    public AuditoriaService() {
        this(new AuditoriaRepository(), new EquipamentoRepository());
    }

    public AuditoriaService(AuditoriaRepository auditoriaRepository, EquipamentoRepository equipamentoRepository) {
        this.auditoriaRepository = auditoriaRepository;
        this.equipamentoRepository = equipamentoRepository;
    }

    public void registrarCriacao(long adminId, String adminNome, EquipamentoResponseDTO criado) {
        try {
            String jsonNovo = jsonMapper.writeValueAsString(criado);
            auditoriaRepository.registrar(
                    adminId, adminNome, "CRIACAO", criado.getId(),
                    "Criou o item '" + criado.getNome() + "' (código: " + criado.getCodigo() + ")",
                    null, jsonNovo
            );
        } catch (JsonProcessingException ignored) {
        }
    }

    public void registrarEdicao(long adminId, String adminNome, Equipamento antigo, EquipamentoResponseDTO novo) {
        try {
            String jsonAntigo = jsonMapper.writeValueAsString(antigo);
            String jsonNovo = jsonMapper.writeValueAsString(novo);
            auditoriaRepository.registrar(
                    adminId, adminNome, "EDICAO", novo.getId(),
                    "Editou o item '" + novo.getNome() + "'",
                    jsonAntigo, jsonNovo
            );
        } catch (JsonProcessingException ignored) {
        }
    }

    public void registrarAjusteQuantidade(long adminId, String adminNome, long equipamentoId, String nomeItem, int delta, int qtdAnterior, int novaQtd) {
        String jsonAntigo = "{\"quantidade\":" + qtdAnterior + "}";
        String jsonNovo = "{\"quantidade\":" + novaQtd + "}";
        auditoriaRepository.registrar(
                adminId, adminNome, "AJUSTE_QUANTIDADE", equipamentoId,
                "Ajustou estoque de '" + nomeItem + "' em " + (delta > 0 ? "+" + delta : delta) + " (de " + qtdAnterior + " para " + novaQtd + ")",
                jsonAntigo, jsonNovo
        );
    }

    /** Snapshot completo da pessoa removida fica em dados_anteriores, para restauração manual. */
    public void registrarRemocaoUsuario(long adminId, String adminNome, Usuario removido) {
        try {
            String jsonAntigo = jsonMapper.writeValueAsString(removido);
            auditoriaRepository.registrar(
                    adminId, adminNome, "REMOCAO_USUARIO", null,
                    "Removeu o usuário '" + removido.getNome() + "'",
                    jsonAntigo, null
            );
        } catch (JsonProcessingException ignored) {
        }
    }

    /** Registra a entrega na transação do chamador. Detalhes só com ids (sem dados pessoais). */
    public void registrarEntrega(Connection conexao, long adminId, String adminNome,
                                 long equipamentoId, String equipamentoNome, String codigo,
                                 long usuarioId, String usuarioNome, long alocacaoId) throws SQLException {
        registrarMovimento(conexao, "ENTREGA", "Entregou", "para", adminId, adminNome,
                equipamentoId, equipamentoNome, codigo, usuarioId, usuarioNome, alocacaoId);
    }

    /** Registra a devolução na transação do chamador. */
    public void registrarDevolucao(Connection conexao, long adminId, String adminNome,
                                   long equipamentoId, String equipamentoNome, String codigo,
                                   long usuarioId, String usuarioNome, long alocacaoId) throws SQLException {
        registrarMovimento(conexao, "DEVOLUCAO", "Recebeu a devolução de", "de", adminId, adminNome,
                equipamentoId, equipamentoNome, codigo, usuarioId, usuarioNome, alocacaoId);
    }

    private void registrarMovimento(Connection conexao, String tipo, String verbo, String prep,
                                    long adminId, String adminNome, long equipamentoId, String equipamentoNome,
                                    String codigo, long usuarioId, String usuarioNome, long alocacaoId)
            throws SQLException {
        String json;
        try {
            json = jsonMapper.writeValueAsString(java.util.Map.of(
                    "alocacaoId", alocacaoId, "usuarioId", usuarioId, "equipamentoId", equipamentoId));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Erro ao serializar detalhes da movimentação.", e);
        }
        auditoriaRepository.registrarNaTransacao(conexao, adminId, adminNome, tipo, equipamentoId,
                verbo + " '" + equipamentoNome + "' (código: " + codigo + ") " + prep + " " + usuarioNome,
                null, json);
    }

    public List<AcaoAuditoria> listarRecentes(int limite) {
        return auditoriaRepository.listarRecentes(limite);
    }

    public void desfazer(long acaoId) {
        AcaoAuditoria acao = auditoriaRepository.buscarPorId(acaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Ação de auditoria não encontrada."));

        if (acao.isDesfeita()) {
            throw new RegraDeNegocioException("Esta ação já foi desfeita anteriormente.");
        }

        switch (acao.getTipoAcao()) {
            case "CRIACAO" -> {
                if (acao.getEquipamentoId() != null) {
                    equipamentoRepository.buscarPorId(acao.getEquipamentoId()).ifPresent(eq -> {
                        if (!equipamentoRepository.possuiAlocacaoAtiva(eq.getId())) {
                            equipamentoRepository.remover(eq.getId());
                        } else {
                            throw new RegraDeNegocioException("Não é possível desfazer a criação: o equipamento já possui alocação ativa.");
                        }
                    });
                }
            }
            case "EDICAO" -> {
                if (acao.getDadosAnteriores() != null && acao.getEquipamentoId() != null) {
                    try {
                        EquipamentoCreateRequestDTO anterior =
                                jsonMapper.readValue(acao.getDadosAnteriores(), EquipamentoCreateRequestDTO.class);
                        equipamentoRepository.editar(
                                acao.getEquipamentoId(), anterior.getNome(), anterior.getCodigo(),
                                anterior.getMarca(), anterior.getDescricao(), anterior.getTipo(),
                                anterior.getQuantidade()
                        );
                    } catch (JsonProcessingException e) {
                        throw new IllegalStateException("Erro ao desserializar dados anteriores.", e);
                    }
                }
            }
            case "AJUSTE_QUANTIDADE" -> {
                if (acao.getDadosAnteriores() != null && acao.getEquipamentoId() != null) {
                    try {
                        var node = jsonMapper.readTree(acao.getDadosAnteriores());
                        if (node.has("quantidade")) {
                            int qtdOriginal = node.get("quantidade").asInt();
                            equipamentoRepository.buscarPorId(acao.getEquipamentoId()).ifPresent(eq -> {
                                int deltaInverso = qtdOriginal - (eq.getQuantidade() != null ? eq.getQuantidade() : 0);
                                if (deltaInverso != 0) {
                                    equipamentoRepository.ajustarQuantidade(eq.getId(), deltaInverso);
                                }
                            });
                        }
                    } catch (JsonProcessingException e) {
                        throw new IllegalStateException("Erro ao processar dados de estoque.", e);
                    }
                }
            }
            case "ENTREGA", "DEVOLUCAO" -> throw new RegraDeNegocioException(
                    "Entrega e devolução não podem ser desfeitas; registre o movimento inverso.");
            case "REMOCAO_USUARIO" -> throw new RegraDeNegocioException("A remoção de usuário não pode ser desfeita.");
            default -> throw new RegraDeNegocioException("Tipo de ação não suportado para desfazer: " + acao.getTipoAcao());
        }

        auditoriaRepository.marcarComoDesfeita(acaoId);
    }
}
