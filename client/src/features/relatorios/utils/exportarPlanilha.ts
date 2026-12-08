import * as XLSX from "xlsx";
import type { RelatorioDetalhe, RelatorioResumo } from "@/lib/types";
import { formatData } from "@/lib/utils";

/**
 * Exporta a lista de relatórios (resumo) como uma planilha .xlsx com uma
 * linha por relatório — útil pra ter uma visão geral de todos os períodos.
 */
export function exportarListaRelatorios(relatorios: RelatorioResumo[]): void {
  const linhas = relatorios.map((relatorio) => ({
    "Período (início)": formatData(relatorio.periodoInicio),
    "Período (fim)": formatData(relatorio.periodoFim),
    "Gerado em": formatData(relatorio.geradoEm),
    "Total de entregas": relatorio.totalEntregas,
    "Total de devoluções": relatorio.totalDevolucoes,
  }));

  const planilha = XLSX.utils.json_to_sheet(linhas);
  const workbook = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(workbook, planilha, "Relatórios");

  XLSX.writeFile(workbook, "almoxaf-relatorios.xlsx");
}

/**
 * Exporta um relatório detalhado como planilha .xlsx com uma aba por seção:
 * Resumo, Entregas, Devoluções e Posse atual — a mesma informação mostrada
 * na tela de detalhe do relatório.
 */
export function exportarRelatorioDetalhe(relatorio: RelatorioDetalhe): void {
  const workbook = XLSX.utils.book_new();

  const abaResumo = XLSX.utils.json_to_sheet([
    {
      "Período (início)": formatData(relatorio.periodoInicio),
      "Período (fim)": formatData(relatorio.periodoFim),
      "Gerado em": formatData(relatorio.geradoEm),
      "Total de entregas": relatorio.totalEntregas,
      "Total de devoluções": relatorio.totalDevolucoes,
    },
  ]);
  XLSX.utils.book_append_sheet(workbook, abaResumo, "Resumo");

  const abaEntregas = XLSX.utils.json_to_sheet(
    relatorio.entregas.map((entrega) => ({
      Equipamento: entrega.equipamentoNome,
      Código: entrega.equipamentoCodigo,
      Usuário: entrega.usuarioNome,
      Identificador: entrega.usuarioIdentificador,
      Data: formatData(entrega.data),
    })),
  );
  XLSX.utils.book_append_sheet(workbook, abaEntregas, "Entregas");

  const abaDevolucoes = XLSX.utils.json_to_sheet(
    relatorio.devolucoes.map((devolucao) => ({
      Equipamento: devolucao.equipamentoNome,
      Código: devolucao.equipamentoCodigo,
      Usuário: devolucao.usuarioNome,
      Identificador: devolucao.usuarioIdentificador,
      Data: formatData(devolucao.data),
    })),
  );
  XLSX.utils.book_append_sheet(workbook, abaDevolucoes, "Devoluções");

  const abaPosseAtual = XLSX.utils.json_to_sheet(
    relatorio.posseAtual.map((posse) => ({
      Equipamento: posse.equipamentoNome,
      Código: posse.equipamentoCodigo,
      Usuário: posse.usuarioNome,
    })),
  );
  XLSX.utils.book_append_sheet(workbook, abaPosseAtual, "Posse atual");

  const nomeArquivo = `almoxaf-relatorio-${relatorio.periodoInicio.slice(0, 10)}-a-${relatorio.periodoFim.slice(0, 10)}.xlsx`;
  XLSX.writeFile(workbook, nomeArquivo);
}
