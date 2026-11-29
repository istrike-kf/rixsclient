import { act, fireEvent, screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { renderApp } from "./test-utils";

describe("Launcher", () => {
  it("onboarding: idioma, visual, conta offline, hardware e entrada no app", async () => {
    renderApp();
    expect(await screen.findByText("Bem-vindo ao Rixs Client")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Continuar" }));
    expect(screen.getByText("Escolha o visual")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: "Claro" }));
    await waitFor(() => expect(document.documentElement.dataset.theme).toBe("light"));
    fireEvent.click(screen.getByRole("button", { name: "Continuar" }));

    // Pular o login mostra "Entrar depois"; com nick inválido aparece o erro.
    expect(screen.getByRole("button", { name: "Entrar depois" })).toBeInTheDocument();
    const nick = screen.getByLabelText("Nick");
    fireEvent.change(nick, { target: { value: "ab" } });
    fireEvent.click(screen.getByRole("button", { name: "Adicionar" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("3 a 16 caracteres");
    fireEvent.change(nick, { target: { value: "Kevinho" } });
    fireEvent.click(screen.getByRole("button", { name: "Adicionar" }));
    expect(await screen.findByText("Conta Kevinho adicionada.")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Continuar" }));

    expect(screen.getByText("Seu computador")).toBeInTheDocument();
    expect(screen.getByText(/2048 MB de RAM/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Começar a jogar" }));
    expect(
      await screen.findByRole("navigation", { name: "Navegação principal" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Kevinho/ })).toBeInTheDocument();
  });

  it("botão JOGAR passa por todos os estados e mostra os logs", async () => {
    const { backend } = renderApp({}, true);
    await backend.addOfflineAccount("Kevinho");
    await act(async () => {
      const { useStore } = await import("./state/store");
      await useStore.getState().refreshAccounts();
    });
    const play = await screen.findByTestId("play-button");
    expect(play).toHaveTextContent("Jogar");
    const seen = new Set<string>();
    const observer = new MutationObserver(() => seen.add(play.dataset.phase ?? ""));
    observer.observe(play, { attributes: true });
    fireEvent.click(play);
    await waitFor(() => expect(play).toHaveAttribute("data-phase", "playing"), { timeout: 2000 });
    expect(play).toHaveTextContent("Jogando");
    expect(await screen.findByText("Jogando em play.exemplo.com")).toBeInTheDocument();
    await waitFor(() => expect(play).toHaveAttribute("data-phase", "idle"), { timeout: 2000 });
    observer.disconnect();
    expect([...seen]).toEqual(
      expect.arrayContaining(["downloading", "verifying", "launching", "playing", "idle"]),
    );
    fireEvent.click(screen.getByRole("button", { name: "Console" }));
    expect(screen.getByRole("log")).toHaveTextContent("Setting user: Jogador");
  });

  it("crash mostra o aviso com o relatório", async () => {
    const { backend } = renderApp({ crash: true }, true);
    await backend.addOfflineAccount("Kevinho");
    const { useStore } = await import("./state/store");
    await act(async () => useStore.getState().refreshAccounts());
    fireEvent.click(await screen.findByTestId("play-button"));
    const alert = await screen.findByRole("alert", {}, { timeout: 2000 });
    expect(alert).toHaveTextContent("O jogo fechou inesperadamente");
    expect(alert).toHaveTextContent("crash-simulado.txt");
  });

  it("sem conta, o botão leva para Contas", async () => {
    renderApp({}, true);
    fireEvent.click(await screen.findByRole("button", { name: "Adicione uma conta para jogar" }));
    expect(screen.getByRole("heading", { name: "Contas" })).toBeInTheDocument();
    // Login Microsoft sem client ID mostra a explicação.
    fireEvent.click(screen.getByRole("button", { name: "Entrar pelo navegador" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("client ID do Azure");
  });

  it("cria, duplica e apaga perfis", async () => {
    renderApp({}, true);
    fireEvent.click(await screen.findByRole("button", { name: "Perfis" }));
    expect(screen.getByText("Rixs Client 1.8.9")).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Novo perfil" }));
    const dialog = screen.getByRole("dialog", { name: "Novo perfil" });
    fireEvent.change(within(dialog).getByLabelText("Nome"), { target: { value: "PvP Bedwars" } });
    fireEvent.click(within(dialog).getByRole("button", { name: "Salvar" }));
    expect(await screen.findByText("PvP Bedwars")).toBeInTheDocument();
    const card = screen.getByText("PvP Bedwars").closest("li")!;
    fireEvent.click(within(card).getByRole("button", { name: "Duplicar" }));
    expect(await screen.findByText("Cópia de PvP Bedwars")).toBeInTheDocument();
    const original = window.confirm;
    window.confirm = () => true;
    fireEvent.click(within(card).getByRole("button", { name: "Apagar PvP Bedwars" }));
    window.confirm = original;
    await waitFor(() => expect(screen.queryByText("PvP Bedwars")).not.toBeInTheDocument());
  });

  it("muda o idioma nas configurações e o atalho Ctrl+, abre a tela", async () => {
    renderApp({}, true);
    await screen.findByRole("navigation");
    fireEvent.keyDown(window, { key: ",", ctrlKey: true });
    const select = screen.getByLabelText("Idioma");
    fireEvent.change(select, { target: { value: "es-ES" } });
    expect(await screen.findByRole("heading", { name: "Ajustes" })).toBeInTheDocument();
    expect(document.documentElement.lang).toBe("es-ES");
  });
});
