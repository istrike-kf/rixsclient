import { useState } from "react";
import { backend, errorMessage } from "../api/backend";
import type { Account, DeviceCodeInfo } from "../api/types";
import { useStore, useT } from "../state/store";
import { Button, inputClass } from "./ui";
import { Icon } from "./Icon";

const NICK = /^[A-Za-z0-9_]{3,16}$/;

export function OfflineAccountForm({ onAdded }: { onAdded?: (a: Account) => void }) {
  const t = useT();
  const refresh = useStore((s) => s.refreshAccounts);
  const [nick, setNick] = useState("");
  const [error, setError] = useState<string | null>(null);
  const valid = NICK.test(nick);
  const submit = async () => {
    if (!valid) {
      setError(t("accounts.nickInvalid"));
      return;
    }
    try {
      const a = await backend().addOfflineAccount(nick);
      setNick("");
      setError(null);
      await refresh();
      onAdded?.(a);
    } catch (e) {
      setError(errorMessage(e));
    }
  };
  return (
    <form
      className="space-y-2"
      onSubmit={(e) => {
        e.preventDefault();
        void submit();
      }}
    >
      <div className="flex gap-2">
        <input
          className={inputClass}
          value={nick}
          maxLength={16}
          placeholder={t("accounts.nick")}
          aria-label={t("accounts.nick")}
          aria-invalid={error !== null}
          onChange={(e) => {
            setNick(e.target.value);
            setError(null);
          }}
        />
        <Button type="submit" variant="primary" disabled={nick.length === 0}>
          {t("accounts.add")}
        </Button>
      </div>
      {error && (
        <p role="alert" className="text-sm text-error">
          {error}
        </p>
      )}
    </form>
  );
}

export function MicrosoftLogin({ onAdded }: { onAdded?: (a: Account) => void }) {
  const t = useT();
  const refresh = useStore((s) => s.refreshAccounts);
  const [busy, setBusy] = useState(false);
  const [code, setCode] = useState<DeviceCodeInfo | null>(null);
  const [error, setError] = useState<string | null>(null);
  const finish = async (p: Promise<Account>) => {
    setBusy(true);
    setError(null);
    try {
      const a = await p;
      await refresh();
      onAdded?.(a);
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
      setCode(null);
    }
  };
  const startCode = async () => {
    setError(null);
    try {
      const info = await backend().deviceCodeStart();
      setCode(info);
      await finish(backend().deviceCodeFinish());
    } catch (e) {
      setError(errorMessage(e));
    }
  };
  return (
    <div className="space-y-3">
      <div className="flex flex-wrap gap-2">
        <Button
          variant="primary"
          disabled={busy}
          onClick={() => void finish(backend().loginMicrosoftBrowser())}
        >
          <Icon name="microsoft" size={16} />
          {t("accounts.loginBrowser")}
        </Button>
        <Button disabled={busy} onClick={() => void startCode()}>
          {t("accounts.loginCode")}
        </Button>
      </div>
      {code && (
        <div className="rounded-md bg-surface-2 p-3 text-sm">
          <p>{t("accounts.codeInstructions", { url: code.verificationUri })}</p>
          <p className="mt-1 font-mono text-2xl font-bold tracking-widest">{code.userCode}</p>
        </div>
      )}
      {busy && <p className="text-sm text-fg-muted">{t("accounts.waiting")}</p>}
      {error && (
        <p role="alert" className="text-sm text-error">
          {error}
        </p>
      )}
    </div>
  );
}
