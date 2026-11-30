// Peças da marca desenhadas em SVG inline (copiadas de assets/logo/rixs-symbol.svg), para poder
// pintar o "R" e o corte separadamente.

const R_BODY =
  "M90 96L330 96L386 152L386 226L330 282L170 282L170 416L90 416ZM170 164L296 164L314 182L314 196L296 214L170 214Z";
const R_LEG = "M236 282L324 282L402 416L314 416Z";
const R_GAP = "M298.94 489.16L447.79 228.69L413.06 208.84L264.21 469.31Z";
const R_SLASH = "M299.69 467.7L429.68 240.22L412.31 230.3L282.32 457.78Z";

/** O "R/" da Rixs. `glyph` e `slash` são cores CSS (ex.: "currentColor", "var(--rx-accent)"). */
export function RixsMark({
  size,
  glyph = "var(--rx-text)",
  slash = "var(--rx-accent)",
  className = "",
  slashClassName = "",
  id = "rx-mark",
}: {
  size: number | string;
  glyph?: string;
  slash?: string;
  className?: string;
  slashClassName?: string;
  id?: string;
}) {
  return (
    <svg
      viewBox="0 0 512 512"
      width={size}
      height={size}
      aria-hidden="true"
      className={className}
      focusable="false"
    >
      <defs>
        <mask id={`${id}-m`} maskUnits="userSpaceOnUse" x="0" y="0" width="512" height="512">
          <rect width="512" height="512" fill="#fff" />
          <path d={R_GAP} fill="#000" />
        </mask>
      </defs>
      <g mask={`url(#${id}-m)`} fill={glyph}>
        <path fillRule="evenodd" d={R_BODY} />
        <path d={R_LEG} />
      </g>
      <path d={R_SLASH} fill={slash} className={slashClassName} />
    </svg>
  );
}
