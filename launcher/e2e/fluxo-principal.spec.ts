import { expect, test } from "@playwright/test";

test.use({ locale: "pt-BR" });

test("onboarding, conta offline, novo perfil e JOGAR", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByText("Bem-vindo ao Rixs Client")).toBeVisible();
  await page.getByRole("button", { name: "Português (Brasil)" }).click();
  await page.getByRole("button", { name: "Continuar" }).click();
  await page.getByRole("button", { name: "Continuar" }).click();

  await page.getByLabel("Nick").fill("Kevinho");
  await page.getByRole("button", { name: "Adicionar" }).click();
  await expect(page.getByText("Conta Kevinho adicionada.")).toBeVisible();
  await page.getByRole("button", { name: "Continuar" }).click();
  await page.getByRole("button", { name: "Começar a jogar" }).click();

  // Novo perfil
  await page.getByRole("navigation").getByRole("button", { name: "Perfis" }).click();
  await page.getByRole("button", { name: "Novo perfil" }).click();
  const dialog = page.getByRole("dialog", { name: "Novo perfil" });
  await dialog.getByLabel("Nome").fill("PvP Bedwars");
  await dialog.getByRole("button", { name: "Salvar" }).click();
  await expect(page.getByText("PvP Bedwars")).toBeVisible();

  // JOGAR com o perfil novo (selecionado ao criar)
  await page.getByRole("navigation").getByRole("button", { name: "Início" }).click();
  await expect(page.getByRole("combobox")).toHaveValue("pvp-bedwars");
  const play = page.getByTestId("play-button");
  await play.click();
  await expect(play).toHaveAttribute("data-phase", "downloading");
  await expect(play).toHaveText("Jogando", { timeout: 10_000 });
  await expect(play).toHaveText("Jogar", { timeout: 10_000 });

  await page.getByRole("navigation").getByRole("button", { name: "Console" }).click();
  await expect(page.getByRole("log")).toContainText("Setting user: Jogador");
});

test("atalho Ctrl+Enter joga", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("button", { name: "Pular" }).click();
  await page.getByRole("navigation").getByRole("button", { name: "Contas" }).click();
  await page.getByLabel("Nick").fill("Steve_BR");
  await page.getByRole("button", { name: "Adicionar" }).click();
  await page.getByRole("navigation").getByRole("button", { name: "Início" }).click();
  await page.keyboard.press("Control+Enter");
  await expect(page.getByTestId("play-button")).not.toHaveAttribute("data-phase", "idle");
});

test("explorar e instalar um mod com dependência", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("button", { name: "Pular" }).click();
  await page.getByRole("navigation").getByRole("button", { name: "Explorar" }).click();
  const card = page.getByRole("listitem").filter({ hasText: "HUD Plus" });
  await card.getByRole("button", { name: "Instalar" }).click();
  const dialog = page.getByRole("dialog", { name: "Instalar HUD Plus" });
  await expect(dialog.getByText("dependência")).toBeVisible();
  await dialog.getByRole("button", { name: "Instalar agora" }).click();
  await expect(page.getByText(/2 arquivo\(s\) instalado\(s\)/)).toBeVisible();
});
