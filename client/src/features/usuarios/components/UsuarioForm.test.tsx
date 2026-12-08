import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { act, fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { UsuarioForm } from "@/features/usuarios/components/UsuarioForm";
import { apiClient } from "@/lib/api-client";

vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

function montar() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <UsuarioForm />
    </QueryClientProvider>,
  );
}

describe("UsuarioForm - prévia tardia", () => {
  it("não sobrescreve o identificador digitado e esconde o alerta ao editar", async () => {
    let resolver: (v: unknown) => void = () => {};
    vi.spyOn(apiClient, "get").mockImplementation(
      () =>
        new Promise((resolve) => {
          resolver = resolve;
        }) as never,
    );
    montar();

    const nome = screen.getByLabelText("Nome completo");
    await act(async () => {
      fireEvent.change(nome, { target: { value: "Ana Beatriz Costa" } });
    });
    await act(async () => {
      fireEvent.blur(nome);
    });

    const ident = screen.getByLabelText("Identificador") as HTMLInputElement;
    await act(async () => {
      fireEvent.change(ident, { target: { value: "meu.manual" } });
    });

    await act(async () => {
      resolver({ identificador: "ana.costa", disponivel: false, sugestao: "ana.b.costa" });
    });

    expect(ident.value).toBe("meu.manual");
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("aplica a prévia quando o usuário não editou o identificador", async () => {
    vi.spyOn(apiClient, "get").mockResolvedValue({
      identificador: "ana.costa",
      disponivel: true,
      sugestao: null,
    } as never);
    montar();

    const nome = screen.getByLabelText("Nome completo");
    await act(async () => {
      fireEvent.change(nome, { target: { value: "Ana Beatriz Costa" } });
    });
    await act(async () => {
      fireEvent.blur(nome);
    });

    const ident = screen.getByLabelText("Identificador") as HTMLInputElement;
    await act(async () => {
      await new Promise((r) => setTimeout(r, 20));
    });
    expect(ident.value).toBe("ana.costa");
  });
});
