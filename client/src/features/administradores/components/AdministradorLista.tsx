import { ShieldAlert, ShieldPlus, Trash2, User } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import {
  useAdministradores,
  usePromoverAdministrador,
  useRemoverAdministrador,
} from "@/features/administradores/api";

export function AdministradorLista() {
  const { data: administradores, isLoading } = useAdministradores();
  const removerAdministrador = useRemoverAdministrador();
  const promoverAdministrador = usePromoverAdministrador();

  if (isLoading) {
    return <p className="text-sm text-muted-foreground">Carregando...</p>;
  }

  if (!administradores || administradores.length === 0) {
    return <p className="text-sm text-muted-foreground">Nenhum usuário cadastrado.</p>;
  }

  async function aoRemover(id: number, nome: string) {
    if (!confirm(`Deseja realmente remover o usuário "${nome}"?`)) return;
    try {
      await removerAdministrador.mutateAsync(id);
      toast.success("Usuário removido com sucesso.");
    } catch (erro) {
      toast.error(erro instanceof Error ? erro.message : "Erro ao remover usuário.");
    }
  }

  async function aoPromover(id: number, nome: string) {
    if (
      !confirm(
        `Promover "${nome}" a administrador master? Essa ação não pode ser desfeita por aqui.`,
      )
    ) {
      return;
    }
    try {
      await promoverAdministrador.mutateAsync(id);
      toast.success(`"${nome}" agora é administrador master.`);
    } catch (erro) {
      toast.error(erro instanceof Error ? erro.message : "Erro ao promover usuário.");
    }
  }

  return (
    <Card>
      <h3 className="mb-4 font-serif text-lg text-foreground">Usuários do Sistema</h3>
      <ul className="flex flex-col gap-3">
        {administradores.map((administrador) => {
          const isAdmin = administrador.perfil === "ADMIN";
          return (
            <li
              key={administrador.id}
              className="flex items-center justify-between gap-3 border-t border-border/60 pt-3 first:border-t-0 first:pt-0"
            >
              <div className="flex items-center gap-3 min-w-0">
                <div
                  className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full ${
                    isAdmin
                      ? "bg-primary text-primary-foreground"
                      : "bg-secondary text-secondary-foreground"
                  }`}
                >
                  {isAdmin ? <ShieldAlert className="h-4 w-4" /> : <User className="h-4 w-4" />}
                </div>
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <p className="truncate text-sm font-medium text-foreground">
                      {administrador.nome}
                    </p>
                    <span
                      className={`inline-flex items-center rounded-full px-2 py-0.5 text-xs font-semibold ${
                        isAdmin ? "bg-primary/10 text-primary" : "bg-muted text-muted-foreground"
                      }`}
                    >
                      {isAdmin ? "Admin" : "Comum"}
                    </span>
                  </div>
                  <p className="truncate text-xs text-muted-foreground">{administrador.usuario}</p>
                </div>
              </div>

              {!isAdmin && (
                <div className="flex items-center gap-1">
                  <Button
                    variante="fantasma"
                    onClick={() => aoPromover(administrador.id, administrador.nome)}
                    className="px-2 py-1 text-primary hover:bg-primary/10"
                    title="Promover a administrador master"
                  >
                    <ShieldPlus className="h-4 w-4" />
                  </Button>
                  <Button
                    variante="fantasma"
                    onClick={() => aoRemover(administrador.id, administrador.nome)}
                    className="px-2 py-1 text-destructive hover:bg-destructive/10"
                    title="Remover usuário comum"
                  >
                    <Trash2 className="h-4 w-4" />
                  </Button>
                </div>
              )}
            </li>
          );
        })}
      </ul>
    </Card>
  );
}
