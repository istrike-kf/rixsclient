import { useState } from "react";
import { backend, errorMessage } from "../api/backend";
import type { OptiFineJar, Profile } from "../api/types";
import { useStore, useT } from "../state/store";
import { Button } from "./ui";

/** Fluxo guiado: abrir o site oficial → achar o arquivo em Downloads → instalar. */
export function OptiFineFlow({
  profile,
  onInstalled,
}: {
  profile: Profile;
  onInstalled: (p: Profile) => void;
}) {
  const t = useT();
  const toast = useStore((s) => s.toast);
  const [found, setFound] = useState<OptiFineJar[] | null>(null);
  const [busy, setBusy] = useState(false);
  const installed = profile.loader === "optifine" && profile.loaderVersion;
  return (
    <div className="space-y-3 rounded-lg border border-border bg-surface-2 p-4 text-sm">
      <p className="font-semibold">{t("optifine.title")}</p>
      <p className="text-fg-muted">{t("optifine.why")}</p>
      {installed && (
        <p className="text-success">
          {t("optifine.installed", { version: profile.loaderVersion ?? "" })}
        </p>
      )}
      <p>{t("optifine.step1")}</p>
      <Button onClick={() => void backend().openUrl("https://optifine.net/downloads")}>
        {t("optifine.open")}
      </Button>
      <p>{t("optifine.step2")}</p>
      <Button
        onClick={() =>
          void backend()
            .optifineFind()
            .then(setFound)
            .catch((e) => toast(errorMessage(e), "error"))
        }
      >
        {t("optifine.find")}
      </Button>
      {found && found.length === 0 && <p className="text-warning">{t("optifine.none")}</p>}
      {found?.map((jar) => (
        <Button
          key={jar.path}
          variant="primary"
          disabled={busy || !profile.id}
          onClick={async () => {
            setBusy(true);
            try {
              onInstalled(await backend().optifineInstall(profile.id, jar));
              toast(t("optifine.installed", { version: jar.version }), "success");
            } catch (e) {
              toast(errorMessage(e), "error");
            } finally {
              setBusy(false);
            }
          }}
        >
          {busy ? t("install.working") : t("optifine.install", { version: jar.version })}
        </Button>
      ))}
      {!profile.id && <p className="text-xs text-fg-muted">{t("optifine.saveFirst")}</p>}
    </div>
  );
}
