import { RotateCcw } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { useAuditoria, useDesfazerAcao } from "@/features/auditoria/api";

export function PainelAuditoria() {
  const { data: acoes, isLoading } = useAuditoria();
  const desfazerAcao = useDesfazerAcao();

  if (isLoading) {
    return <p className="text-sm text-muted-foreground">Carregando histórico de auditoria...</p>;
  }

  if (!acoes || acoes.length === 0) {
    return <p className="text-sm text-muted-foreground">Nenhuma ação registrada para auditoria.</p>;
  }

  async function aoDesfazer(id: number) {
    if (!confirm("Deseja realmente reverter esta alteração?")) return;
    try {
      await desfazerAcao.mutateAsync(id);
      toast.success("Ação desfeita com sucesso!");
    } catch (erro) {
      toast.error(erro instanceof Error ? erro.message : "Erro ao desfazer ação.");
    }
  }

  return (
    <Card>
      <div className="mb-4">
        <h3 className="font-serif text-lg font-semibold text-foreground">
          Histórico de Alterações dos Usuários
        </h3>
        <p className="text-xs text-muted-foreground">
          Acompanhe o que os operadores fizeram e desfaça ações caso necessário.
        </p>
      </div>

      <div className="flex flex-col gap-3">
        {acoes.map((acao) => (
          <div
            key={acao.id}
            className={`flex flex-col md:flex-row md:items-center justify-between gap-3 border rounded-lg p-3 ${
              acao.desfeita ? "opacity-60 bg-muted/30" : "bg-card"
            }`}
          >
            <div className="flex flex-col gap-1 min-w-0">
              <div className="flex items-center gap-2">
                <span className="rounded bg-secondary px-2 py-0.5 text-xs font-semibold text-secondary-foreground">
                  {acao.tipoAcao}
                </span>
                <span className="text-xs font-semibold text-foreground">
                  {acao.administradorNome}
                </span>
                <span className="text-xs text-muted-foreground">
                  {new Date(acao.criadoEm).toLocaleString("pt-BR")}
                </span>
                {acao.desfeita && (
                  <span className="rounded bg-destructive/10 px-1.5 py-0.5 text-[10px] font-semibold text-destructive">
                    Desfeita
                  </span>
                )}
              </div>
              <p className="text-sm text-foreground">{acao.descricao}</p>
            </div>

            {!acao.desfeita && acao.tipoAcao !== "ENTREGA" && acao.tipoAcao !== "DEVOLUCAO" && (
              <Button
                variante="secundaria"
                onClick={() => aoDesfazer(acao.id)}
                disabled={desfazerAcao.isPending}
                className="shrink-0 gap-1.5 text-xs py-1.5 px-3"
              >
                <RotateCcw className="h-3.5 w-3.5" />
                Desfazer ação
              </Button>
            )}
          </div>
        ))}
      </div>
    </Card>
  );
}
