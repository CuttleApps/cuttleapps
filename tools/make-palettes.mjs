// Writes the app's colours to go with each icon to ui/Palettes.kt.
//
// Needs Google's colour tool, kept out of the repo:
//   npm install --prefix /tmp/mcu @material/material-color-utilities@0.4.0 tsx
//   NODE_PATH=/tmp/mcu/node_modules /tmp/mcu/node_modules/.bin/tsx tools/make-palettes.mjs
//
// Reef is Cuttle Apps' own colour, and stays in Theme.kt.
import { createRequire } from 'node:module';
import { writeFileSync } from 'node:fs';
const { Hct, SchemeVibrant, SchemeTonalSpot, argbFromHex } = createRequire(import.meta.url)('@material/material-color-utilities');

const SEEDS = {
  OCEAN: ['#0A4FA3', SchemeVibrant],
  CORAL: ['#B8430F', SchemeVibrant],
  URCHIN: ['#5B3FA0', SchemeTonalSpot],
  ANEMONE: ['#A8205F', SchemeVibrant],
  KELP: ['#4B6300', SchemeVibrant],
  DEEP: ['#0E6E8C', SchemeTonalSpot],
};
const ROLES = [
  'primary', 'onPrimary', 'primaryContainer', 'onPrimaryContainer', 'inversePrimary',
  'secondary', 'onSecondary', 'secondaryContainer', 'onSecondaryContainer',
  'tertiary', 'onTertiary', 'tertiaryContainer', 'onTertiaryContainer',
  'background', 'onBackground', 'surface', 'onSurface', 'surfaceVariant', 'onSurfaceVariant',
  'surfaceTint', 'inverseSurface', 'inverseOnSurface', 'outline', 'outlineVariant',
  'surfaceBright', 'surfaceDim', 'surfaceContainerLowest', 'surfaceContainerLow',
  'surfaceContainer', 'surfaceContainerHigh', 'surfaceContainerHighest',
];

const hex = (argb) => 'Color(0x' + (argb >>> 0).toString(16).toUpperCase().padStart(8, '0') + ')';
const scheme = (seed, Kind, dark) => {
  const s = new Kind(Hct.fromInt(argbFromHex(seed)), dark, 0);
  const values = ROLES.map((r) => `${r} = ${hex(s[r])}`);
  const lines = [];
  for (let i = 0; i < values.length; i += 4) lines.push('            ' + values.slice(i, i + 4).join(', ') + ',');
  return `${dark ? 'darkColorScheme' : 'lightColorScheme'}(\n${lines.join('\n')}\n        )`;
};

let out = `// Written by tools/make-palettes.mjs.
package io.github.shoalapps.shoal.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import io.github.shoalapps.shoal.IconChoice

/** The app's colours to go with each icon. Reef's are in Theme.kt. */
internal fun palette(choice: IconChoice, dark: Boolean): ColorScheme? = when (choice) {
    IconChoice.REEF -> null
`;
for (const [name, [seed, Kind]] of Object.entries(SEEDS)) {
  out += `    IconChoice.${name} ->
        if (dark) ${scheme(seed, Kind, true)}
        else ${scheme(seed, Kind, false)}
`;
}
writeFileSync(new URL('../app/src/main/java/io/github/shoalapps/shoal/ui/Palettes.kt', import.meta.url), out + '}\n');
