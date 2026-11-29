import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { renderApp } from "./test-utils";

describe("Explorar e conteúdo", () => {
  it("busca, instala com dependência e gerencia os mods do perfil", async () => {
    renderApp({}, true);
    fireEvent.click(await screen.findByRole("button", { name: "Explorar" }));
    expect(await screen.findByText("HUD Plus", {}, { timeout: 2000 })).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Buscar mods/), { target: { value: "hud" } });
    await waitFor(() => expect(screen.queryByText("Legacy Fabric API")).not.toBeInTheDocument(), {
      timeout: 2000,
    });

    const card = (await screen.findByText("HUD Plus", {}, { timeout: 2000 })).closest("li")!;
    expect(screen.queryByText("Legacy Fabric API")).not.toBeInTheDocument();
    fireEvent.click(within(card).getByRole("button", { name: "Instalar" }));
    const dialog = await screen.findByRole("dialog", { name: "Instalar HUD Plus" });
    expect(await within(dialog).findByText("dependência")).toBeInTheDocument();
    expect(within(dialog).getByText(/Legacy Fabric API/)).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "Instalar agora" }));
    expect(
      await screen.findByText(/2 arquivo\(s\) instalado\(s\) em Rixs Client 1.8.9/),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Perfis" }));
    const profile = screen.getByText("Rixs Client 1.8.9").closest("li")!;
    fireEvent.click(within(profile).getByRole("button", { name: "Conteúdo" }));
    const content = await screen.findByRole("dialog", { name: "Conteúdo de Rixs Client 1.8.9" });
    expect(await within(content).findByText("HUD Plus")).toBeInTheDocument();
    const toggle = within(content).getByRole("switch", { name: "Ligado: HUD Plus" });
    expect(toggle).toHaveAttribute("aria-checked", "true");
    fireEvent.click(toggle);
    await waitFor(() =>
      expect(within(content).getByRole("switch", { name: "Ligado: HUD Plus" })).toHaveAttribute(
        "aria-checked",
        "false",
      ),
    );
    fireEvent.click(within(content).getByRole("button", { name: "Remover HUD Plus" }));
    await waitFor(() => expect(within(content).queryByText("HUD Plus")).not.toBeInTheDocument());
  });

  it("perfil vanilla não recebe mods e avisa no conteúdo", async () => {
    const { backend } = renderApp({}, true);
    await backend.createProfile((await import("./api/types")).newProfile({ name: "Puro" }));
    const { useStore } = await import("./state/store");
    await useStore.getState().refreshProfiles();
    fireEvent.click(await screen.findByRole("button", { name: "Perfis" }));
    const card = (await screen.findByText("Puro")).closest("li")!;
    fireEvent.click(within(card).getByRole("button", { name: "Conteúdo" }));
    const content = await screen.findByRole("dialog");
    fireEvent.click(within(content).getByRole("radio", { name: "Mods" }));
    expect(await within(content).findByText(/mods precisam do Legacy Fabric/)).toBeInTheDocument();
  });

  it("editor mostra o fluxo guiado do OptiFine", async () => {
    renderApp({}, true);
    fireEvent.click(await screen.findByRole("button", { name: "Perfis" }));
    fireEvent.click(screen.getByRole("button", { name: "Novo perfil" }));
    const dialog = screen.getByRole("dialog");
    fireEvent.click(within(dialog).getByRole("radio", { name: "OptiFine" }));
    expect(within(dialog).getByText(/licença do OptiFine não deixa/)).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "Procurar na pasta Downloads" }));
    expect(await within(dialog).findByText(/Nenhum OptiFine 1.8.9 encontrado/)).toBeInTheDocument();
  });

  it("armário escolhe a capa e importa skin", async () => {
    renderApp({}, true);
    fireEvent.click(await screen.findByRole("button", { name: "Armário" }));
    const brasa = screen.getByRole("button", { name: "Brasa" });
    fireEvent.click(brasa);
    await waitFor(() => expect(brasa).toHaveAttribute("aria-pressed", "true"));
    const { useStore } = await import("./state/store");
    expect(useStore.getState().settings.cape).toBe("brasa");
    const input = document.querySelector('input[type="file"]') as HTMLInputElement;
    const file = new File([new Uint8Array([137, 80, 78, 71])], "minha.png", { type: "image/png" });
    fireEvent.change(input, { target: { files: [file] } });
    expect(await screen.findByText("minha")).toBeInTheDocument();
    await waitFor(() => expect(useStore.getState().settings.skin).toBe("minha.png"));
  });
});
