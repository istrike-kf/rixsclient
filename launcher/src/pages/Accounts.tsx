import { useState } from "react";
import { backend, errorMessage } from "../api/backend";
import { MicrosoftLogin, OfflineAccountForm } from "../components/AccountForms";
import { Icon } from "../components/Icon";
import { Button, Card, EmptyState, ErrorState, PageHeader } from "../components/ui";
import { useStore, useT } from "../state/store";

export function Accounts() {
  const t = useT();
  const accounts = useStore((s) => s.accounts);
  const refresh = useStore((s) => s.refreshAccounts);
  const [error, setError] = useState<string | null>(null);
  const act = async (fn: () => Promise<unknown>) => {
    try {
      await fn();
      await refresh();
    } catch (e) {
      setError(errorMessage(e));
    }
  };
  const hasMicrosoft = accounts.accounts.some((a) => a.kind === "microsoft");

  return (
    <div className="mx-auto max-w-3xl space-y-6 p-8">
      <PageHeader title={t("nav.accounts")} />
      {error && <ErrorState message={error} onRetry={() => setError(null)} />}
      {accounts.accounts.length === 0 ? (
        <EmptyState icon="accounts" text={t("accounts.empty")} />
      ) : (
        <ul className="divide-y divide-border overflow-hidden rounded-lg border border-border bg-surface-1">
          {accounts.accounts.map((a) => {
            const inUse = accounts.selected === a.id;
            return (
              <li key={a.id} className="flex items-center gap-3 p-4">
                <span className="grid h-10 w-10 place-items-center rounded-md bg-surface-3 text-accent">
                  <Icon name={a.kind === "microsoft" ? "microsoft" : "user"} />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="font-semibold">{a.name}</p>
                  <p className="text-xs text-fg-muted">
                    {a.kind === "microsoft"
                      ? t("account.microsoft.badge")
                      : t("account.offline.badge")}
                  </p>
                </div>
                {inUse ? (
                  <span className="flex items-center gap-1 text-sm font-medium text-success">
                    <Icon name="check" size={16} />
                    {t("accounts.inUse")}
                  </span>
                ) : (
                  <Button onClick={() => void act(() => backend().selectAccount(a.id))}>
                    {t("accounts.use")}
                  </Button>
                )}
                <Button
                  variant="ghost"
                  onClick={() => void act(() => backend().removeAccount(a.id))}
                >
                  {t("accounts.remove")}
                </Button>
              </li>
            );
          })}
        </ul>
      )}
      <div className="grid gap-4 md:grid-cols-2">
        <Card>
          <h2 className="mb-1 font-bold">{t("accounts.microsoftTitle")}</h2>
          <p className="mb-4 text-sm text-fg-muted">{t("accounts.microsoftHelp")}</p>
          <MicrosoftLogin />
        </Card>
        <Card>
          <h2 className="mb-1 font-bold">{t("accounts.offlineTitle")}</h2>
          <p className="mb-4 text-sm text-fg-muted">{t("accounts.offlineHelp")}</p>
          <OfflineAccountForm />
        </Card>
      </div>
      {!hasMicrosoft && (
        <p className="text-sm text-fg-muted">
          {t("accounts.buyCard")}{" "}
          <a
            className="font-medium text-accent hover:underline"
            href="https://www.minecraft.net/store/minecraft-java-bedrock-edition-pc"
            target="_blank"
            rel="noreferrer"
          >
            {t("accounts.buyLink")}
          </a>
        </p>
      )}
    </div>
  );
}
