import { describe, expect, it } from "vitest";
import { LOCALES, catalog, detectLocale, translate } from ".";

describe("i18n", () => {
  it("todos os idiomas têm exatamente as mesmas chaves do pt-BR", () => {
    const reference = Object.keys(catalog("pt-BR")).sort();
    for (const locale of LOCALES) {
      expect(Object.keys(catalog(locale)).sort(), locale).toEqual(reference);
    }
  });

  it("nenhum texto está vazio", () => {
    for (const locale of LOCALES) {
      for (const [key, value] of Object.entries(catalog(locale))) {
        expect(value.trim(), `${locale}:${key}`).not.toBe("");
      }
    }
  });

  it("detecta o idioma do sistema com pt-BR como padrão", () => {
    expect(detectLocale(["pt-BR"])).toBe("pt-BR");
    expect(detectLocale(["pt-PT"])).toBe("pt-BR");
    expect(detectLocale(["es-AR", "en"])).toBe("es-ES");
    expect(detectLocale(["en-GB"])).toBe("en-US");
    expect(detectLocale(["ja-JP"])).toBe("pt-BR");
    expect(detectLocale([])).toBe("pt-BR");
  });

  it("traduz chaves", () => {
    expect(translate("en-US", "common.play")).toBe("Play");
    expect(translate("pt-BR", "common.play")).toBe("Jogar");
  });
});
